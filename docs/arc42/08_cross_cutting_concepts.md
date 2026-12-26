# 8. Cross-Cutting Concepts

Cross-cutting concepts govern recurring patterns, architectural principles, and shared implementations across multiple modules in Cheesse.

---

## 8.1 Domain Models & Polymorphic Serialization

Cheesse uses `kotlinx.serialization` for communication across HTTP and WebSockets.

### 8.1.1 Polymorphic WebSocket Messages

Real-time WebSocket communication relies on sealed class hierarchies annotated with `@Serializable`:

```kotlin
@Serializable
sealed class ClientMessage {
    @Serializable
    data class Move(val moveUci: String) : ClientMessage()

    // Since protocol version 2
    @Serializable
    data object Resign : ClientMessage()

    @Serializable
    data object RequestTakeback : ClientMessage()

    @Serializable
    data class RespondTakeback(val accept: Boolean) : ClientMessage()
}

@Serializable
sealed class ServerMessage {
    @Serializable
    data class Move(
        val fen: String,
        val startFen: String? = null, // optional for compatibility with older servers
        val movesUci: List<String> = emptyList(),
        val clock: ClockState? = null,
    ) : ServerMessage()

    @Serializable
    data class Error(val message: String) : ServerMessage()

    @Serializable
    data object GameStart : ServerMessage()

    // Since protocol version 2
    @Serializable
    data class Snapshot(
        val startFen: String,
        val movesUci: List<String>,
        val outcome: GameOutcome? = null,
        val opponentConnected: Boolean? = null,
        val opponentForfeitInMs: Long? = null,
        val timeControl: TimeControl? = null,
        val clock: ClockState? = null,
    ) : ServerMessage()

    @Serializable
    data class GameEnded(val outcome: GameOutcome) : ServerMessage()

    @Serializable
    data class PlayerPresence(val color: PlayerColor, val connected: Boolean, val forfeitInMs: Long? = null) : ServerMessage()

    @Serializable
    data class TakebackRequested(val by: PlayerColor) : ServerMessage()

    @Serializable
    data class TakebackResolved(val accepted: Boolean) : ServerMessage()

    @Serializable
    data object Unknown : ServerMessage() // never sent
}
```

- **Compile-Time Safety**: Sealed hierarchies ensure exhaustive handling on both client and server.
- **Backwards Compatibility** (ADR-010): Web clients can be older than the server.
  - New optional fields can be added at any time: unknown JSON properties are ignored via `ignoreUnknownKeys = true`.
  - New `ServerMessage` types need a protocol version. `GameConnection` drops messages that are newer than the version announced by the client, and an exhaustive `when` forces every new type to declare its version.
  - Clients decode unknown types to `ServerMessage.Unknown` and ignore them.
  - Clients send `ClientMessage` types other than `Move` only after a `Snapshot`, because older servers close the connection on unknown types.
  - The type names are the fully qualified class names, so message classes must not be moved or renamed. `MessageFormatTest` checks the exact JSON.

---

## 8.2 Reactive Concurrency & Streaming

Cheesse relies on asynchronous, non-blocking concurrency throughout both client and server.

```mermaid
graph LR
    subgraph Client Concurrency
        UserInput["User Gesture"] --> ScreenModelScope["ScreenModel CoroutineScope"]
        ScreenModelScope --> ChannelOut["Channel<ClientMessage>"]
        ChannelOut --> KtorWS["Ktor WebSocket Client"]
        KtorWS --> Incoming["Channel<ServerMessage>"]
        Incoming --> SessionState["StateFlow<GameSessionState>"]
        SessionState --> StateFlowUI["StateFlow<GameState>"]
    end

    subgraph Server Concurrency
        Netty["Netty Event Loop"] --> WebFluxFilter["RequestLogging WebFilter"]
        WebFluxFilter --> WSHandler["GameSessionWebSocketHandler (Mono / Flux)"]
        WSHandler --> MonoCoroutines["Kotlin Coroutines (mono { ... })"]
        MonoCoroutines --> R2DBC["Spring Data R2DBC (Non-blocking Driver)"]
        MonoCoroutines --> Queue["Outbound queue per connection"]
        Queue --> Netty
    end
```

- **Project Reactor & Coroutines Bridge**: Server uses `kotlinx-coroutines-reactor` (`mono { ... }`) to seamlessly interoperate between Project Reactor reactive types (`Mono`, `Flux`) and idiomatic Kotlin suspending functions.
- **One Writer per Connection**: Broadcasts, replies and timers only add to the queue of a `GameConnection`. A single coroutine drains it, so sends never overlap on a session.
- **One Coroutine per Client Connection**: `ReconnectingGameConnection` connects, reads and waits between attempts in a single coroutine. Cancelling it closes the socket. Every `catch` around suspending calls rethrows `CancellationException`.
- **Server Timers**: `GameTimers` runs delayed actions as coroutines in a scope that ends with the application. An action holds the lock of its game (`GameLocks`), and so does the code that cancels it, so a cancelled timer never fires. State changes still go through `GameStore`, which rejects them if the game has already ended.
- **The Server Keeps the Time**: Only the server decides that a time is up. It measures with the injected `java.time.Clock`, so tests can calculate with fixed instants. A late move loses on time even if the timer has not fired yet.
- **Durations, not Timestamps**: Messages carry remaining milliseconds, because the clocks of client and server may differ. Clients turn them into a deadline on a monotonic clock.
- **Client Reactive Flows**: State is propagated reactively to the UI using `StateFlow` (for current state snapshot) and `SharedFlow` (for event streams).

---

## 8.3 Anonymous Token-Based Security & Authentication

Cheesse intentionally eliminates user registration and credential management while maintaining match integrity.

```mermaid
graph TD
    subgraph Token Distribution
        CreateReq["POST /games"] --> TokenGen["Server Generates 2 Secure UUIDs"]
        TokenGen --> JoinToken["joinToken (Public to Opponent)"]
        TokenGen --> PlayerToken1["playerToken #1 (Private to Host)"]
        JoinReq["POST /games/join (joinToken)"] --> TokenGen2["Server Generates 1 Secure UUID"]
        TokenGen2 --> PlayerToken2["playerToken #2 (Private to Guest)"]
    end

    subgraph Authentication & Validation
        WSConnect["WS Connect ?playerToken=..."] --> AuthCheck{"Matches playerToken #1 or #2?"}
        AuthCheck -->|Yes| Authorize["Authorize Participant & Assign Color"]
        AuthCheck -->|No| Reject["Close with 1008 POLICY_VIOLATION"]
    end
```

- **Separation of Secrets**: The `joinToken` only authorizes claiming a seat. Once joined, gameplay requires the secret `playerToken`.
- **Token Leakage Prevention**: Responses to clients and WebSocket broadcasts never expose the opponent's `playerToken` or `playerId`.

---

## 8.4 Error Handling & HTTP Status Mapping

Error handling follows a strict separation between transport protocols and domain errors:

### 8.4.1 REST Layer (`GameExceptionHandler`)

Domain exceptions thrown during REST calls are intercepted centrally by `@RestControllerAdvice`:

```kotlin
@RestControllerAdvice
class GameExceptionHandler {
    @ExceptionHandler(GameNotFoundException::class)
    fun handleNotFound(ex: GameNotFoundException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf("error" to (ex.message ?: "Not Found")))

    @ExceptionHandler(GameFullException::class)
    fun handleGameFull(ex: GameFullException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.CONFLICT).body(mapOf("error" to (ex.message ?: "Conflict")))

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(ex: IllegalArgumentException): ResponseEntity<Map<String, String>> =
        ResponseEntity.status(HttpStatus.BAD_REQUEST).body(mapOf("error" to (ex.message ?: "Bad Request")))
}
```

### 8.4.2 WebSocket Layer (`GameSessionCoordinator`)

WebSocket errors are segregated into recoverable and unrecoverable failures:
- **Recoverable (Turn or Move Violation, Game Already Over)**: Replies to the sender with `ServerMessage.Error("It is not your turn")` (or `"Illegal move: ..."`, `"Waiting for an opponent to join"`, `"Game is over: ..."`, and the reasons why a takeback is not possible).
- **Unrecoverable (Auth Failure / Malformed JSON)**: Closes connection with standard WebSocket close codes (`1008 POLICY_VIOLATION` for auth, `1007 BAD_DATA` for malformed JSON).

### 8.4.3 Client Side of a Connection

- `ServerMessage.Error` rolls the board back to the last history confirmed by the server.
- A lost connection is not an error for the user: the client shows "Reconnecting…" and retries until it succeeds or the player leaves (scenario 6.4). `1008` is final, because the same token would be rejected again.
- The client pings the server every 20 seconds, so a dead connection is noticed even when nobody moves. Browsers offer no way to send pings, so the web client relies on the browser reporting the loss.

---

## 8.5 State Management & MVI UI Architecture

The client UI is powered by Voyager `ScreenModel`:

1. **State Immutability**: All states (`HomeUiState`, `GameState`) are immutable data classes.
2. **State Updates via Coroutines**: ViewModels mutate state using `MutableStateFlow.update { ... }` inside `screenModelScope`.
3. **Polymorphic Game Sessions**: The UI binds to `GameSession` polymorphically:
   - `OfflineGameSession.isTurnAllowed(color)` always returns `true`.
   - `MultiplayerGameSession.isTurnAllowed(color)` validates that `color == playerColor`.
   This ensures that UI logic never has to check concrete session types.
4. **Open Screens Live in Memory**: `openScreensSaver` replaces Voyager's default saver, which would serialize the screens when Android puts the app in the background. That crashed the app, because a running game cannot be serialized. Games survive the background and a rotation. If Android ends the process, the app starts with the menu and the game cannot be resumed.

---

## 8.5.1 UI Design System

All client styling goes through the Cheesse design system (ADR-008):

1. **Tokens, not literals**: Screens read colors from `MaterialTheme.colorScheme` and board colors from `CheesseTheme.boardColors`. Hex values live only in `ui/theme/Color.kt` and `BoardColors.kt`.
2. **Dark mode**: `CheesseTheme` follows `isSystemInDarkTheme()` and swaps both the Material color scheme and the `BoardColors`.
3. **Typography**: Nunito is bundled in `composeResources/font` (license in `composeResources/files/nunito_OFL.txt`), so all targets render identical text.
4. **Motion**: Animations use the shared specs in `Motion` (piece moves, snap-back, button press, dialog entrance, color changes). Screen changes slide and fade, with the direction following Voyager's push/pop.
5. **Components**: Screens use the components in `ui/components/` instead of styling Material widgets inline.
6. **Engine data for highlights**: The last move and the checked king's square come from `ChessBoardState.lastMove` / `checkedKingSquare`, computed by `DefaultChessEngineAdapter`. The UI never inspects the engine directly.

---

## 8.5.2 Client Settings

The server URL is stored with Jetpack DataStore behind `SettingsRepository`. Every platform provides the place and creates one store per process:

| Platform | Place |
|---|---|
| Android | `datastore/` in the files directory of the app |
| iOS | `Application Support` directory of the app |
| Desktop | `~/.config/cheesse` or `$XDG_CONFIG_HOME/cheesse` (Linux), `~/Library/Application Support/Cheesse` (macOS), `%APPDATA%\Cheesse` (Windows) |
| Web | `localStorage` with the key `cheesse-settings`. The default of DataStore, `sessionStorage`, would be lost when the tab closes |

- `parseServerUrl` is the only way into the storage, and also checks what comes out of it. It only accepts `http` and `https` addresses with a host, and brings equal addresses into the same form.
- Unreadable data counts as empty, and errors while saving are only logged. The app then uses the default `http://127.0.0.1:8080`.
- Changing the server closes the shared `HttpClient` and every connection with it, so saving the same address again does nothing.

---

## 8.6 Persistence & Schema Evolution

Database persistence is handled by Spring Data R2DBC against a single normalized table:

```sql
CREATE TABLE IF NOT EXISTS games (
    id BIGSERIAL PRIMARY KEY,
    fen VARCHAR(255) NOT NULL DEFAULT 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',
    pgn TEXT NOT NULL DEFAULT '',
    join_token UUID NOT NULL UNIQUE,
    white_player_id BIGINT,
    white_player_token UUID,
    black_player_id BIGINT,
    black_player_token UUID
);

-- Idempotent upgrade: move history for threefold repetition (ADR-007).
ALTER TABLE games ADD COLUMN IF NOT EXISTS start_fen VARCHAR(255);
UPDATE games SET start_fen = fen WHERE start_fen IS NULL;
ALTER TABLE games ALTER COLUMN start_fen SET DEFAULT 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
ALTER TABLE games ALTER COLUMN start_fen SET NOT NULL;
ALTER TABLE games ADD COLUMN IF NOT EXISTS move_history TEXT NOT NULL DEFAULT '';
```

Status and result (`status`, `winner`, `end_reason`), `created_at`, `updated_at` and `version` are added the same way (ADR-009): add nullable, backfill, then set the default and `NOT NULL`. The full script is [`schema.sql`](../../server/src/main/resources/schema.sql).

- **Status**: `WAITING` (created) → `ACTIVE` (both seats taken) → `FINISHED` (with `end_reason`, and `winner` unless it is a draw). A move that ends the game stores the move and the outcome in one write.
- **Clocks**: `time_initial_ms`, `time_increment_ms`, `white_remaining_ms`, `black_remaining_ms` and `turn_started_at` are `NULL` in unlimited games. The remaining times are those at the start of the current turn. The time used since then is calculated from `turn_started_at` and never written while a player is thinking.
- **Optimistic Locking**: `GameEntity.version` is a Spring Data `@Version`. All changes to a running game go through `GameStore.update`, which reloads and re-evaluates when another write came first. The seat assignment queries bypass this mechanism and increment `version` themselves.

- **Schema Evolution**: `schema.sql` runs on every startup (`spring.sql.init.mode: always`), so schema changes are written as idempotent `ALTER TABLE ... IF NOT EXISTS` statements below the `CREATE TABLE`. `fen` is a cached copy of the position reached by replaying `start_fen` + `move_history`.

- **Cleanup**: `GameCleanupJob` (`@Scheduled`, as a suspending function) deletes `WAITING` games by `created_at` and `ACTIVE` games by `updated_at`. `FINISHED` games are kept permanently. It skips games with a connected player, and the `DELETE` repeats status and age, so a join or move in the meantime wins. An `ACTIVE` game that is already over on the board or on time is stored as `FINISHED` instead.

- **Atomic Seat Assignment**: Concurrency-safe SQL queries ensure that two players attempting to join the same match simultaneously cannot double-claim a seat:
  ```sql
  UPDATE games
  SET black_player_id = :playerId, black_player_token = :playerToken,
      status = 'ACTIVE', updated_at = :now, version = version + 1
  WHERE id = :gameId AND black_player_id IS NULL;
  ```
  If affected row count is not 1, a `GameFullException` is raised immediately.
