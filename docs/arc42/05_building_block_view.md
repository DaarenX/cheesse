# 5. Building Block View

The building block view presents the static structural decomposition of Cheesse into modules, packages, and components.

---

## 5.1 Level 1: Whitebox Overall System

At the highest level of abstraction, the system consists of the client application (`:composeApp`), the shared library (`:shared`), the reactive server (`:server`), and the relational database (`PostgreSQL`).

```mermaid
graph TD
    subgraph Client Application [":composeApp"]
        UI["Compose UI Layer"]
        ScreenModels["Voyager ScreenModels"]
        ClientData["Client Services & Networking"]
        UI --> ScreenModels
        ScreenModels --> ClientData
    end

    subgraph Shared Library [":shared"]
        APIModels["API Models & DTOs"]
        Messages["Client & Server Messages"]
        DomainChess["Domain Models (Piece, Square, Move, Result)"]
        CEA["ChessEngineAdapter / DefaultChessEngineAdapter"]
        EngineLib["chess-core (Encapsulated)"]
        CEA --> EngineLib
    end

    subgraph Backend Server [":server"]
        Controllers["REST & WebSocket Handlers"]
        Domain["Game Domain Service"]
        Persistence["R2DBC Repository & Entities"]
        Controllers --> Domain
        Domain --> Persistence
    end

    subgraph Database
        PostgreSQL[("PostgreSQL")]
    end

    ClientData -->|Depends on| APIModels
    ClientData -->|Depends on| Messages
    ClientData -->|Depends on| CEA
    ClientUI -->|Depends on| DomainChess
    Controllers -->|Depends on| APIModels
    Controllers -->|Depends on| Messages
    Domain -->|Depends on| CEA
    Persistence <-->|R2DBC SQL| PostgreSQL
```

### Contained Components (Level 1)

| Building Block | Primary Responsibility |
|---|---|
| **`:composeApp`** | Multiplatform client providing UI presentation, user input handling, animations, and Ktor-based networking using decoupled domain models. |
| **`:shared`** | Target-independent domain DTOs, polymorphic JSON message contracts, chess domain models, engine adapter (`ChessEngineAdapter`), and protocol constants. |
| **`:server`** | Reactive Spring Boot backend orchestrating match matchmaking, player authentication, authoritative move calculation via `ChessEngineAdapter`, and live WebSocket routing. |
| **`PostgreSQL`** | Relational storage for persistent games, board FEN/PGN state, move history, join tokens, and assigned player identifiers. |

---

## 5.2 Level 2: Component Decompositions

### 5.2.1 Whitebox `:shared`

The `:shared` module provides the shared contracts, engine abstraction, and domain models between clients and backend:

- **`xyz.daaren.cheesse.Constants`**: Defines global constants such as default `SERVER_PORT = 8080` and `DEFAULT_FEN`.
- **`xyz.daaren.cheesse.domain.chess.ChessEngineAdapter`**: Multiplatform interface and implementation (`DefaultChessEngineAdapter`) encapsulating `chess-core` operations (`applyMove`, `takeBack`, `activePlayerColor`, `getBoardState`). `applyMove` and `getBoardState` take a `ChessGameHistory` (start FEN + UCI moves) and replay it, so draw rules that depend on earlier positions (threefold repetition) are evaluated. Moves after the game has ended are rejected with `ChessMoveResult.GameOver`. `getBoardState` also reports captured pieces, the last move and, when the side to move is in check, its king's square (used for board highlights), as well as all moves in standard notation (`ChessMoveList`). These come directly from `chess-core`, so promotions and custom start positions are handled there.
- **`xyz.daaren.cheesse.domain.chess.ChessModels`**: Clean domain types (`ChessPiece`, `ChessPieceType`, `ChessSquare`, `ChessMove`, `ChessGameResult`, `ChessBoardState`, `ChessMoveResult`) isolating presentation layers from third-party engine classes.
- **`xyz.daaren.cheesse.api.GameRequests`**:
  - `CreateGameRequest`: Encapsulates host color preference (`WHITE`, `BLACK`, `RANDOM`) and the optional `timeControl`.
  - `JoinGameRequest`: Contains the target `token` string for joining a lobby.
- **`xyz.daaren.cheesse.api.GameResponses`**:
  - `GameResponse`: Returns game state (`id`, `fen`, `pgn`, player IDs, and the optional `status` and `outcome`).
  - `CreateGameResponse`: Returns credentials for lobby creator (`gameId`, `joinToken`, `playerId`, `playerToken`, `color`, `timeControl`).
  - `JoinGameResponse`: Returns credentials for joining player (`gameId`, `playerId`, `playerToken`, `color`, `timeControl`).
- **`xyz.daaren.cheesse.api.GameOutcome`**: `GameStatus` (`WAITING`, `ACTIVE`, `FINISHED`), `GameEndReason` and `GameOutcome(winner, reason)`, where no winner means a draw. `ChessGameResult.toOutcome()` maps results on the board to it; resignation, timeout and abandonment only exist as outcomes.
- **`xyz.daaren.cheesse.api.TimeControl`**: `TimeControl(initialMs, incrementMs)`, where a missing time control means unlimited time, and `ClockState(whiteMs, blackMs, running)`.
- **`xyz.daaren.cheesse.api.GameMoveMessage`**:
  - `ClientMessage`: Sealed class for inbound frames (`Move(moveUci: String)`, and since protocol version 2 `Resign`, `RequestTakeback` and `RespondTakeback(accept)`).
  - `ServerMessage`: Sealed class for outbound frames (`Move(fen: String, startFen: String?, movesUci: List<String>)`, `Error(message: String)`, `GameStart`, and since protocol version 2 `Snapshot(startFen, movesUci, outcome, …)`, `GameEnded(outcome)`, `PlayerPresence(color, connected, forfeitInMs)`, `TakebackRequested(by)` and `TakebackResolved(accepted)`). `Unknown` stands in for types of newer servers.

### 5.2.2 Whitebox `:server`

The `:server` module implements a clean layered architecture:

```mermaid
graph TD
    subgraph Presentation Layer
        GC["GameController (REST)"]
        GEH["GameExceptionHandler (@RestControllerAdvice)"]
        WS["GameSessionWebSocketHandler (WebSocket)"]
        COORD["GameSessionCoordinator"]
        REG["GameConnectionRegistry"]
    end

    subgraph Domain Layer
        GS["GameService"]
        GPS["GamePlayService"]
        RULES["GameRules, TakebackRules"]
        TIME["GameTimekeeper"]
        STORE["GameStore (optimistic locking)"]
        CEC["ChessEngineConfiguration (@Bean ChessEngineAdapter)"]
        GModels["Game, PlayerSeat, AuthenticatedParticipant, PlayerActionResult"]
        GExceptions["GameNotFoundException, GameFullException"]
    end

    subgraph Persistence Layer
        GR["GameRepository (CoroutineCrudRepository)"]
        GE["GameEntity (@Table('games'))"]
        GPM["GamePersistenceMapper (toDomainModel)"]
    end

    GC --> GS
    GEH -.->|Intercepts exceptions from| GC
    WS --> COORD
    COORD --> REG
    COORD --> GS
    COORD --> GPS
    GPS --> RULES
    RULES --> TIME
    RULES --> CEC
    TIME --> CEC
    GPS --> STORE
    GS --> STORE
    GS --> GR
    STORE --> GR
    GR --> GE
    GPM -.->|Converts| GE
```

- **`GameController`**: Spring WebFlux REST controller exposing `/games` endpoints. Methods are concise single expressions delegating directly to `GameService`.
- **`GameExceptionHandler`**: `@RestControllerAdvice` converting domain exceptions into standardized HTTP responses (404 Not Found, 409 Conflict, 400 Bad Request).
- **`GameSessionWebSocketHandler`**, **`GameSessionCoordinator`**, **`GameConnectionRegistry`**: The WebSocket gateway, see 5.3.2. Authentication is delegated to `GameService` and move execution to `GamePlayService`.
- **`GameService`**: Creates, joins and looks up games: transactional lobby creation, atomic player seat assignments and token authentication.
- **`GamePlayService`**: Everything that can happen in a running game: moves, takebacks, resignation, abandonment, starting the clock and timeouts. Combines `GameRules`, `TakebackRules` and `GameStore`.
- **`GameRules`**: Decides what an action does to a game, without saving anything. Rejects everything in `WAITING` and `FINISHED` games.
- **`TakebackRules`**: Decides whether a player has a move to take back, and what the game looks like without it. Whether the opponent agrees is up to `TakebackNegotiator`.
- **`GameTimekeeper`** and **`GameClock`**: `GameClock` is the pure calculation of both clocks. `GameTimekeeper` applies it to games with the injected `java.time.Clock` and decides how a timeout ends.
- **`GameStore`**: Loads games and saves changes with optimistic locking and bounded retries.
- **`ChessEngineConfiguration`**: Spring `@Configuration` defining a `@Bean` supplying the shared `DefaultChessEngineAdapter` to `GameRules` and `GameTimekeeper`.
- **`GameRepository`**: R2DBC repository executing reactive queries (`findByJoinToken`, atomic SQL queries `assignWhitePlayer` and `assignBlackPlayer`).

### 5.2.3 Whitebox `:composeApp`

The client module organizes UI and domain logic according to MVI:

```mermaid
graph TD
    subgraph UI Screens & Dialogs
        HS["HomeScreen"]
        GS["GameScreen"]
        SS["SettingsScreen"]
    end

    subgraph ViewModels (ScreenModels)
        HSM["HomeScreenModel"]
        GSM["GameScreenModel"]
        SVM["SettingsViewModel"]
    end

    subgraph Data & Networking
        CSS["ChessServerService / ChessServerServiceImpl"]
        GSession["GameSession (Offline / Multiplayer)"]
        RGC["ReconnectingGameConnection"]
        HCM["HttpClientManager (createHttpClient)"]
        SR["SettingsRepository (DataStore)"]
        LL["LobbyLinks"]
    end

    HS --> HSM
    GS --> GSM
    SS --> SVM
    HSM --> CSS
    HSM --> GSession
    GSM --> GSession
    SVM --> CSS
    GSession --> RGC
    CSS --> RGC
    CSS --> HCM
    CSS --> SR
    LL --> HS
```

- **Screens**:
  - `HomeScreen` (`ui/menu/`): Hero with logo, action card (local game, create online game, join game, settings), the dialogs to create a game, to join one and to confirm an unknown server (`HomeDialogs.kt`), the waiting lobby with its link (`LobbyCard.kt`), and errors as a snackbar.
  - `GameScreen` (`ui/game/`): Lays out the board between two `PlayerBar`s with the moves in a single line below (portrait), or beside the bars and the list of moves (landscape, `GameLayout.kt`). The left and right arrow keys step through the moves. The bars show the captured pieces, a disconnected opponent and, in timed games, the clock (`Countdown.kt`). It also shows the dialogs of a game (`GamePrompts.kt`, `GameDialogs.kt`) and the state of a takeback request (`TakebackPrompt.kt`). Leaving a running online game asks for confirmation first (`GameExit`), also for the Android back gesture, which `App` passes to screens that implement `BackInterceptor`.
  - `SettingsScreen`: Allows users to configure and persist the backend server URL, and rejects anything but `http` and `https` addresses with a host.
- **Move history** (`ui/game/history/`): `MoveHistoryPanel` and `MoveHistoryStrip` show the moves, `HistoryControls` the buttons and arrow keys. `HistoryView` in `ui/game/` decides which position is shown.
- **Board** (`ui/game/board/`):
  - `Chessboard` / `BoardInteractionState`: Players move by dragging a piece, or by clicking it and then its target. Holds only UI state: selection, open promotion and the last drop.
  - `BoardBackground` / `BoardCoordinates`: Canvas drawing of squares, highlights (last move, selection, check) and labels.
  - `BoardPiece` / `PieceGlyph`: Draggable, animated pieces drawn as outlined glyphs.
  - `MoveHints`: Animated dots and capture rings for the selected piece.
  - Pure helpers with tests: `BoardGeometry` (square offsets, the square under a position, castling rook origins), `ClickDecision` (`resolveClick`), `MoveDecision` (`resolveMove`), `BoardDrops` (`piecePlacements`), and `CapturedMaterial` in `ui/game/`.
- **Design system**:
  - `ui/theme/`: `CheesseTheme`, light/dark color schemes, Nunito typography, shapes, `BoardColors` (`LocalBoardColors`) and `Motion` specs.
  - `ui/components/`: `CheesseButton`, `CheesseCard`, `CheesseDialog`, `CheesseTopBar`, `SegmentedChoice`, `StatusBanner`, `PulsingDot`, `CheeseHolesBackground`.
- **ScreenModels**:
  - `HomeScreenModel`: Manages lobby state, token and link inputs, waiting room status, and navigation events. Its `OnlineGameLauncher` owns an online session until the game starts and closes it when the player cancels; afterwards `GameScreenModel` owns it and closes it when the screen is left.
  - `GameScreenModel`: Manages the interactive chessboard state, move legality calculation and turn enforcement. `GameStateFactory` combines the session with the `HistoryView`: everything on the board describes the shown position, while turn, clock and result always describe the game itself. Moves are only possible in the latest position.
- **Data & Services**:
  - `ChessServerService`: High-level networking facade for REST calls and WebSocket connection establishment. Every request waits until the saved server URL is loaded.
  - `SettingsRepository`: The settings that survive a restart, stored with DataStore (see 8.5.2).
  - `LobbyInvite`: Builds and parses lobby links (see chapter 3). `LobbyLinks` holds a link that was opened outside of the app until the home screen can use it. During a game, `OpenedLinkHandler` asks before the player leaves it.
  - `GameSession`: Polymorphic abstraction (`isTurnAllowed`, `sendMove`, and `state` as a `StateFlow` of history, outcome and connection) with implementations `OfflineGameSession` (local game) and `MultiplayerGameSession` (online game). The latter folds every `ServerMessage` into its state, so screens that start observing late miss nothing. It shows a move before the server confirms it and takes it back when the server answers with `Error`. What only one of them can do is an own interface: `UndoableSession` for local games and `TakebackNegotiation` for online games.
  - `ClockReading`: The clocks as the server last reported them. Counts down locally on a monotonic clock until the next report, and never ends a game itself.
  - `GameSessionConnection`: The connection of an online game: `messages`, `send`, `close` and `state` (`Connecting`, `Connected`, `Reconnecting`, `Closed(reason)`). `ReconnectingGameConnection` implements it on top of a `GameSocketConnector` (one connection attempt, implemented with Ktor by `KtorGameSocketConnector`) and `ReconnectBackoff` (the waiting times), so the retry behaviour is tested without a network.
  - `AppDependencies`: Application dependency injection module binding singletons, providers, and factory view models. Every platform creates one per process and passes in its storage for the settings. On Android it belongs to `CheesseApplication`, so it survives the activity.

---

## 5.3 Level 3: Detailed Whitebox of Critical Components

### 5.3.1 `GamePlayService`, `GameRules` & `GameStore`

A move is a pure function from the current `Game` to a `GameChange` (a result for the player, plus the new state if there is one). `GameStore` handles loading, saving and concurrency:

```kotlin
suspend fun executeMove(player: AuthenticatedParticipant, moveUci: String): PlayerActionResult =
    gameStore.update(player.gameId) { game -> rules.move(game, player.color, moveUci) }
        ?: PlayerActionResult.GameNotFound
```

`GameRules.move` checks in this order:

1. The game is `WAITING` → `WaitingForOpponent`; it already has an outcome → `GameOver`.
2. The time of the player to move is up → `GameEnded` with `TIMEOUT`, even if the timer has not fired yet.
3. It is the other player's turn → `NotYourTurn`.
4. The engine replays the full history and validates the move → `IllegalMove`, or `Success` with the new FEN, PGN and history. If the move ends the game, `FINISHED` and the outcome are part of the same write.

Resignation and abandonment work the same way: the change finishes the game if it is `ACTIVE`, and does nothing otherwise. A takeback (`TakebackRules.takeBack`) removes one half-move, or two if the opponent has already answered, and recalculates FEN and PGN.

`GameStore.update` saves with optimistic locking (`games.version`). If another write got in between, it reloads the game and evaluates the change again, at most five times (ADR-009).

### 5.3.2 WebSocket Connections (`websocket/game/`)

| Class | Responsibility |
|---|---|
| `GameSessionWebSocketHandler` | Lifetime of one socket: a reader for incoming text frames and a single writer that drains the outbound queue and then closes the socket. |
| `GameSessionAuthenticator` | Turns the handshake (game id, `playerToken`, `protocolVersion`) into a `GameConnection`, or rejects it with a close status. |
| `GameConnection` | Participant, protocol version and outbound queue. Any thread may call `send` and `close`. Messages that the client's version does not know are dropped here. |
| `GameConnectionRegistry` | The connections of every game, in memory (see R-01). Knows which colors are connected and broadcasts to a game. |
| `GameSessionCoordinator` | Reacts to connects, messages and disconnects, and decides who is told what. |
| `PlayerPresenceMonitor` | Announces when a player disappears or returns, and lets players who stay away lose by abandonment. |
| `GameClockMonitor` | Starts the clock when both players are connected for the first time, and ends the game when a clock reaches zero. |
| `TakebackRequests` | The open takeback request of every game, in memory. |
| `TakebackNegotiator` | Checks takeback requests, passes them on and carries them out once the opponent accepts. |
| `GameMessageFactory` | Builds `Move` and `Snapshot` from a game. |
| `GameEndAnnouncer` | Broadcasts `GameEnded`, stops all timers of the game and cancels an open takeback request. |
| `GameTimers` | Runs delayed actions under the lock of their game, in memory. |
| `ConnectionHeartbeat` | Pings the client and closes the connection when it shows no sign of life. |
| `GameCleanupJob` | Regularly deletes abandoned lobbies and games that nobody is connected to. |
| `GameLocks` | Handles the events of one game one after the other, so messages arrive in the order in which the changes were saved. |

- On connect, the player receives a `Snapshot`. If both colors are connected, `GameStart` is broadcast. Two connections of the same player do not start a game.
- A successful move is broadcast as `Move`, followed by `GameEnded` if it finished the game. A rejected move is answered with `Error` to the sender only.
- Malformed JSON and unknown message types close the connection.
