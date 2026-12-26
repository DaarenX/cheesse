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
- **`xyz.daaren.cheesse.domain.chess.ChessEngineAdapter`**: Multiplatform interface and implementation (`DefaultChessEngineAdapter`) encapsulating `chess-core` operations (`applyMove`, `activePlayerColor`, `getBoardState`). `applyMove` and `getBoardState` take a `ChessGameHistory` (start FEN + UCI moves) and replay it, so draw rules that depend on earlier positions (threefold repetition) are evaluated. Moves after the game has ended are rejected with `ChessMoveResult.GameOver`. `getBoardState` also reports captured pieces, the last move and, when the side to move is in check, its king's square (used for board highlights). These come directly from `chess-core`, so promotions and custom start positions are handled there.
- **`xyz.daaren.cheesse.domain.chess.ChessModels`**: Clean domain types (`ChessPiece`, `ChessPieceType`, `ChessSquare`, `ChessMove`, `ChessGameResult`, `ChessBoardState`, `ChessMoveResult`) isolating presentation layers from third-party engine classes.
- **`xyz.daaren.cheesse.api.GameRequests`**:
  - `CreateGameRequest`: Encapsulates host color preference (`WHITE`, `BLACK`, `RANDOM`).
  - `JoinGameRequest`: Contains the target `token` string for joining a lobby.
- **`xyz.daaren.cheesse.api.GameResponses`**:
  - `GameResponse`: Returns game state (`id`, `fen`, `pgn`, player IDs, and the optional `status` and `outcome`).
  - `CreateGameResponse`: Returns credentials for lobby creator (`gameId`, `joinToken`, `playerId`, `playerToken`, `color`).
  - `JoinGameResponse`: Returns credentials for joining player (`gameId`, `playerId`, `playerToken`, `color`).
- **`xyz.daaren.cheesse.api.GameOutcome`**: `GameStatus` (`WAITING`, `ACTIVE`, `FINISHED`), `GameEndReason` and `GameOutcome(winner, reason)`, where no winner means a draw. `ChessGameResult.toOutcome()` maps results on the board to it; resignation, timeout and abandonment only exist as outcomes.
- **`xyz.daaren.cheesse.api.GameMoveMessage`**:
  - `ClientMessage`: Sealed class for inbound frames (`Move(moveUci: String)`).
  - `ServerMessage`: Sealed class for outbound frames (`Move(fen: String, startFen: String?, movesUci: List<String>)`, `Error(message: String)`, `GameStart`).

### 5.2.2 Whitebox `:server`

The `:server` module implements a clean layered architecture:

```mermaid
graph TD
    subgraph Presentation Layer
        GC["GameController (REST)"]
        GEH["GameExceptionHandler (@RestControllerAdvice)"]
        WS["GameSessionWebSocketHandler (WebSocket)"]
    end

    subgraph Domain Layer
        GS["GameService"]
        GPS["GamePlayService"]
        STORE["GameStore (optimistic locking)"]
        CEC["ChessEngineConfiguration (@Bean ChessEngineAdapter)"]
        GModels["Game, PlayerSeat, AuthenticatedParticipant, MoveExecutionResult"]
        GExceptions["GameNotFoundException, GameFullException"]
    end

    subgraph Persistence Layer
        GR["GameRepository (CoroutineCrudRepository)"]
        GE["GameEntity (@Table('games'))"]
        GPM["GamePersistenceMapper (toDomainModel)"]
    end

    GC --> GS
    GEH -.->|Intercepts exceptions from| GC
    WS --> GS
    WS --> GPS
    GPS --> CEC
    GPS --> STORE
    GS --> STORE
    GS --> GR
    STORE --> GR
    GR --> GE
    GPM -.->|Converts| GE
```

- **`GameController`**: Spring WebFlux REST controller exposing `/games` endpoints. Methods are concise single expressions delegating directly to `GameService`.
- **`GameExceptionHandler`**: `@RestControllerAdvice` converting domain exceptions into standardized HTTP responses (404 Not Found, 409 Conflict, 400 Bad Request).
- **`GameSessionWebSocketHandler`**: WebSocket gateway managing concurrent socket sessions in `sessionsByGameId`. Delegates authentication to `GameService` and move execution to `GamePlayService`.
- **`GameService`**: Creates, joins and looks up games: transactional lobby creation, atomic player seat assignments and token authentication.
- **`GamePlayService`**: Decides what a move does to a game, including rejecting moves in `WAITING` and `FINISHED` games.
- **`GameStore`**: Loads games and saves changes with optimistic locking and bounded retries.
- **`ChessEngineConfiguration`**: Spring `@Configuration` defining a `@Bean` supplying the shared `DefaultChessEngineAdapter` to `GamePlayService`.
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
        HCM["HttpClientManager (createHttpClient)"]
    end

    HS --> HSM
    GS --> GSM
    SS --> SVM
    HSM --> CSS
    HSM --> GSession
    GSM --> GSession
    SVM --> CSS
    CSS --> HCM
```

- **Screens**:
  - `HomeScreen` (`ui/menu/`): Hero with logo, action card (local game, create online game, join with token, settings), the create/join dialogs (`HomeDialogs.kt`), the waiting lobby (`LobbyCard.kt`), and errors as a snackbar.
  - `GameScreen` (`ui/game/`): Lays out the board between two `PlayerBar`s (portrait) or beside them (landscape, `GameLayout.kt`), and shows the promotion and game-over dialogs (`GameDialogs.kt`).
  - `SettingsScreen`: Allows users to configure and persist the backend server URL.
- **Board** (`ui/game/board/`):
  - `Chessboard`: Orchestrates selection, drops and promotion; holds only UI state.
  - `BoardBackground` / `BoardCoordinates`: Canvas drawing of squares, highlights (last move, selection, check) and labels.
  - `BoardPiece` / `PieceGlyph`: Draggable, animated pieces drawn as outlined glyphs.
  - `MoveHints`: Animated dots and capture rings.
  - Pure helpers with tests: `BoardGeometry` (square offsets, castling rook origins), `DropDecision` (`resolveDrop`), `BoardDrops` (`piecePlacements`), and `CapturedMaterial` in `ui/game/`.
- **Design system**:
  - `ui/theme/`: `CheesseTheme`, light/dark color schemes, Nunito typography, shapes, `BoardColors` (`LocalBoardColors`) and `Motion` specs.
  - `ui/components/`: `CheesseButton`, `CheesseCard`, `CheesseDialog`, `CheesseTopBar`, `SegmentedChoice`, `PulsingDot`, `CheeseHolesBackground`.
- **ScreenModels**:
  - `HomeScreenModel`: Manages lobby state, token inputs, waiting room status, and navigation events.
  - `GameScreenModel`: Manages the interactive chessboard state, move legality calculation, turn enforcement, and piece capture diffing.
- **Data & Services**:
  - `ChessServerService`: High-level networking facade for REST calls and WebSocket connection establishment.
  - `GameSession`: Polymorphic abstraction (`isTurnAllowed`, `sendMove`, `updates`) with implementations `OfflineGameSession` (local game) and `MultiplayerGameSession` (online game).
  - `KodeinProvider`: Application dependency injection module binding singletons, providers, and factory view models.

---

## 5.3 Level 3: Detailed Whitebox of Critical Components

### 5.3.1 `GamePlayService`, `GameStore` & `ChessEngineAdapter`

A move is a pure function from the current `Game` to a `GameChange` (a result for the player, plus the new state if there is one). `GameStore` handles loading, saving and concurrency:

```kotlin
suspend fun executeMove(player: AuthenticatedParticipant, moveUci: String): MoveExecutionResult =
    gameStore.update(player.gameId) { game -> game.evaluateMove(player.color, moveUci) }
        ?: MoveExecutionResult.GameNotFound
```

`evaluateMove` checks in this order:

1. The game is `WAITING` → `WaitingForOpponent`; it already has an outcome → `GameOver`.
2. It is the other player's turn → `NotYourTurn`.
3. The engine replays the full history and validates the move → `IllegalMove`, or `Success` with the new FEN, PGN and history. If the move ends the game, `FINISHED` and the outcome are part of the same write.

`GameStore.update` saves with optimistic locking (`games.version`). If another write got in between, it reloads the game and evaluates the change again, at most five times (ADR-009).

### 5.3.2 `GameSessionWebSocketHandler` Connection Registry

The WebSocket handler tracks active sessions per game using thread-safe data structures:
- `sessionsByGameId = ConcurrentHashMap<Long, MutableSet<WebSocketSession>>()`
- Upon session open: session is authenticated and added to `sessionsByGameId[gameId]`. If 2 sessions are active, `ServerMessage.GameStart` is broadcast.
- Upon message arrival: `processMove` calls `gamePlayService.executeMove` and resolves the appropriate `SessionAction`:
  - `SessionAction.Broadcast`: Send new board FEN and the full move history to all active sessions in the match.
  - `SessionAction.Reply`: Send error notice back to the acting session only.
  - `SessionAction.Close`: Terminate connection on unrecoverable violation (e.g. malformed JSON or invalid token).
- Upon session close: The session is removed from `sessionsByGameId[gameId]`. If the set becomes empty, the game entry is evicted from memory.
