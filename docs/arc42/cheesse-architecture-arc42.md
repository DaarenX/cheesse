# 1. Introduction and Goals

Cheesse is a modern, cross-platform multiplayer chess application built on Kotlin Multiplatform (KMP) and Compose Multiplatform, backed by a reactive Spring Boot service with PostgreSQL persistence. It allows players to play chess locally (pass-and-play) or online in real-time with peer-to-peer matchmaking through shareable join tokens.

---

## 1.1 Requirements Overview

### 1.1.1 Core Functional Goals

- **Local Pass-and-Play (`OfflineGameSession`)**:
  - Two players can play on a single shared screen on any supported client platform.
  - Turn rotation, legal move calculation, piece capture tracking, and game over state detection (checkmate, stalemate, draw rules) occur entirely locally without server round-trips.

- **Online Multiplayer Matchmaking (`MultiplayerGameSession`)**:
  - **Lobby Creation**: A user can create a multiplayer game, specifying a color preference (`WHITE`, `BLACK`, or `RANDOM`). The backend allocates a unique game instance, generates an anonymous `playerToken` for the host, and a shareable `joinToken`.
  - **Lobby Joining**: An opponent enters the shareable `joinToken` to join the waiting game. The backend validates token validity, ensures no duplicate joins occur, assigns the remaining color, and generates the joiner's `playerToken`.

- **Real-Time Synchronized Gameplay**:
  - Both players connect via persistent WebSockets to `/ws/game-session/{id}?playerToken={playerToken}`.
  - When both players are connected, the server automatically broadcasts a `ServerMessage.GameStart` event.
  - Moves are sent as UCI strings (`e2e4`, `g1f3`, `e7e8q` for promotion) over WebSockets.
  - Server strictly validates turn sequence, move legality, and maintains authoritative FEN and PGN states.
  - Verified move updates are broadcast to both clients instantly as FEN snapshots.

- **Interactive Chessboard UI**:
  - Drag-and-drop piece manipulation with responsive pixel-to-board coordinate mapping; rejected drops spring back to their square.
  - Move target indicators that pop in on pick-up (dots for silent moves, rings for captures).
  - Highlights for the last move, the picked-up piece and a king in check.
  - Animated moves: the opponent's last move (including the castling rook) glides from its origin square.
  - Player bars showing each side's captured pieces, material lead and an animated turn indicator.
  - Manual board perspective rotation (rotate board 180° for White or Black perspective).
  - Pawn promotion piece selection dialog (Queen, Rook, Bishop, Knight).
  - Game over dialog announcing outcome (Checkmate with winner, Stalemate, Threefold repetition, Fifty-move rule, Insufficient material).
  - Configurable server URL in application settings with dynamic client reconnection.
  - Cheese-themed design system with light and dark mode and a bundled Nunito font (see ADR-008).

---

## 1.2 Quality Goals

| Priority | Quality Goal | Motivation & Metric |
|:---|:---|:---|
| **1** | **Low Latency & High Responsiveness** | Real-time chess moves must synchronize between clients within `< 100ms` on typical networks. The backend utilizes non-blocking reactive I/O (Spring WebFlux + R2DBC + Project Reactor) to achieve high session concurrency with minimal thread footprint and memory overhead. |
| **2** | **Multiplatform Consistency & Code Reuse** | Common chess domain rules, network DTOs, serialization protocols, and UI components must be shared seamlessly across Desktop (JVM), Web (Wasm), Android, and iOS. UI behavior and piece movements must behave identically on all target platforms. |
| **3** | **Server-Authoritative Game Integrity** | Clients cannot manipulate turn order, game board state, or make illegal moves. All state transitions, legality checks, and player authentication are strictly validated on the backend before being committed to PostgreSQL and broadcast. |
| **4** | **Frictionless Anonymous Onboarding** | Players can create lobbies and join games instantly without requiring email registration, password creation, or third-party OAuth authentication. Secure random UUID tokens prevent unauthorized move injection. |

---

## 1.3 Stakeholders

| Role / Stakeholder | Goal & Perspective | Expectations from Architecture |
|---|---|---|
| **End Users / Chess Players** | Play frictionless chess games locally or with friends online. | Instant UI feedback, clear board visuals, low lag, no forced registration. |
| **Application Maintainers** | Maintain and evolve the codebase across 4 target platforms. | Unified Kotlin codebase, maximum code sharing, clean separation of concerns, fast feedback test suites. |
| **Backend & Infrastructure Operators** | Host the backend server at minimal resource cost. | Lightweight non-blocking reactive stack, low memory footprint, Docker containerization, easy PostgreSQL setup. |
| **Open Source Contributors** | Add features (move history, chess clocks, Elo matchmaking). | Standardized architecture (arc42), clear conventions (Ktlint, Gradle version catalogs), modular boundaries. |
# 2. Architecture Constraints

Architecture constraints define the organizational, technical, and process-oriented boundaries that shape Cheesse's design.

---

## 2.1 Technical Constraints

### 2.1.1 Platform & Toolchain Constraints

- **Programming Language**: Kotlin is the uniform language across all modules (`:shared`, `:server`, `:composeApp`, `:androidApp`).
- **Java Virtual Machine**: A single JVM toolchain/target version (configured in the module `build.gradle.kts` files) is used for backend compilation, desktop client execution, and Android builds.
- **Client Platforms**:
  - **Desktop (JVM)**: Native desktop distribution (macOS DMG/ICNS, Linux DEB, Windows MSI).
  - **Web (Wasm)**: Kotlin/Wasm (`wasmJs`) with browser distribution executing over modern WebAssembly-enabled browsers.
  - **Android**: Android SDK levels (`minSdk`, `compileSdk`, `targetSdk`) are defined in `gradle/libs.versions.toml`.
  - **iOS**: Target architectures `iosArm64` (physical device) and `iosSimulatorArm64` packaged as static frameworks (`ComposeApp.framework`).

### 2.1.2 Framework & Runtime Constraints

- **Backend Reactive Stack**:
  - Spring Boot built exclusively on reactive Spring WebFlux.
  - Asynchronous database communication via Spring Data R2DBC (`r2dbc-postgresql`) connecting to PostgreSQL.
  - Strict prohibition against blocking calls (no `Mono.block()`, `Thread.sleep()`, or blocking JDBC drivers).
- **Client UI & Architecture**:
  - Compose Multiplatform utilizing Material 3 components.
  - Voyager navigation framework with `ScreenModel` architecture.
  - Dependency injection powered by Kodein DI (`kodein-di-framework-compose`).
  - Jetpack DataStore (`datastore-preferences-core`) for settings on every target.
- **Networking & Serialization**:
  - Ktor Client utilizing engine adapters per target (`ktor-client-cio` on JVM and Android, `ktor-client-darwin` on iOS, `ktor-client-js-wasm-js` on Web). `ktor-client-android` has no WebSocket support, and `ktor-client-okhttp` ignores the ping interval of the client. CIO supports TLS up to version 1.2 and does not apply Android's block on unencrypted HTTP, so `http://` server URLs work.
  - WebSockets for bi-directional real-time communication.
  - `kotlinx.serialization` with polymorphic JSON encoding across both client and server.
- **Chess Engine**:
  - `xyz.daaren:chess-core` is the multiplatform chess engine for board validation, legal move computation, and FEN/PGN string parsing.

---

## 2.2 Organizational Constraints

- **Build System**: Gradle multi-project build with Kotlin DSL (`build.gradle.kts`, `settings.gradle.kts`) and typesafe project accessors (`enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")`).
- **Pinned webpack**: The root build script overrides the webpack version of the Kotlin plugin. Webpack 5.105 to 5.108 leave a bare `import.meta` in the bundle, and browsers then refuse to load the web client.
- **ktlint in `:server`**: Spring's dependency management would force the Kotlin version of the project on ktlint, so its configurations are exempt from it.
- **Centralized Dependencies**: All library and plugin versions must be managed through the Gradle Version Catalog (`gradle/libs.versions.toml`).
- **Open Source Licensing**: All components, dependencies, and media assets must adhere to permissive open-source licenses compatible with Apache 2.0 / MIT.
- **Automated Verification**:
  - Integration testing backed by Testcontainers (`testcontainers-postgresql`, managed by the Spring Boot BOM) with Spring Boot `@ServiceConnection` running on an active Docker daemon.

---

## 2.3 Conventions and Standards

- **Code Style & Linting**:
  - Ktlint (via `org.jlleitschuh.gradle.ktlint`) is enforced across all subprojects.
  - Code formatting checked via `./gradlew ktlintCheck` and corrected via `./gradlew ktlintFormat`.
  - Composable functions use PascalCase naming convention per `.editorconfig`.
- **Compiler Flags**:
  - Strict JSR-305 compiler arguments (`-Xjsr305=strict`) enabled on the `:server` module.
- **Testing Conventions**:
  - JUnit 5 (`org.junit.jupiter`) and `kotlin.test`.
  - Test naming follows descriptive backtick syntax: `fun `anonymous users can create a game and join exactly once`()`.
- **Architectural Guidelines**:
  - Code inside `:shared/src/commonMain` must remain strictly target-agnostic without platform imports.
  - Controller methods must delegate directly to `GameService` without handling raw transport-specific try/catch blocks; errors are mapped using `@RestControllerAdvice` (`GameExceptionHandler`).
# 3. Context and Scope

Context and scope define the boundaries of the Cheesse system, showing how external actors, companion clients, and infrastructure integrate with the application.

---

## 3.1 Business Context

From a business and domain perspective, Cheesse enables players to either play locally or connect over an IP network to play synchronized multiplayer chess.

```mermaid
graph TD
    PlayerA["Host Player (White / Black / Random)"]
    PlayerB["Joining Player (Opponent)"]
    LocalPlayers["Local Players (Pass-and-Play)"]

    subgraph Cheesse System
        CheesseClient["Cheesse Multiplatform Client (Desktop / Web / Android / iOS)"]
        CheesseServer["Cheesse Reactive Backend Server"]
    end

    LocalPlayers -->|Plays on single device| CheesseClient
    PlayerA -->|1. Creates Lobby via REST| CheesseClient
    CheesseClient -->|2. Requests Game Creation| CheesseServer
    CheesseServer -->|3. Issues joinToken & playerToken| CheesseClient
    PlayerA -.->|4. Shares lobby link or joinToken out-of-band| PlayerB
    PlayerB -->|5. Opens link or enters joinToken| CheesseClient
    CheesseClient -->|6. Requests Join| CheesseServer
    CheesseServer -->|7. Issues playerToken & Assigns Color| CheesseClient
    PlayerA <-->|8. Real-time UCI Moves via WebSocket| CheesseServer
    PlayerB <-->|8. Real-time UCI Moves via WebSocket| CheesseServer
```

### Business Actors and External Interfaces

| Actor / External System | Description | Interaction Form |
|---|---|---|
| **Host Player** | The creator of a multiplayer game lobby. Selects color preference, receives a join token, and waits for an opponent. | Interacts via Cheesse Compose UI on their device. |
| **Guest Player** | The opponent who opens a shared lobby link, or enters the link or join token, to participate in a created match. | Interacts via Cheesse Compose UI on their device. |
| **Local Players** | Two individuals sharing a single physical device in pass-and-play mode. | Interacts via Cheesse Compose UI offline. |
| **Out-of-Band Messenger** | External channels (chat apps, email, QR codes) used by the host to transmit the alphanumeric join token to the guest. | Manual user copy-paste or link sharing. |

---

## 3.2 Technical Context

The technical context details the protocols, ports, data formats, and network channels that cross system boundaries.

```mermaid
graph LR
    subgraph Client Tier
        ClientApp["Cheesse Client (Compose Multiplatform)"]
    end

    subgraph Server Tier
        Backend["Spring Boot WebFlux Server (:server)"]
    end

    subgraph Database Tier
        DB[("PostgreSQL Database")]
    end

    ClientApp -->|HTTP POST /games JSON| Backend
    ClientApp -->|HTTP POST /games/join JSON| Backend
    ClientApp -->|HTTP GET /games/{id} JSON| Backend
    ClientApp <-->|WebSocket ws://:8080/ws/game-session/{id}?playerToken={token}&protocolVersion=2 JSON| Backend
    Backend <-->|R2DBC TCP Port 5432 Reactive SQL| DB
```

### Technical Interface Specifications

#### 1. REST Endpoints (HTTP/1.1 or HTTP/2, JSON)

| Method | URI Path | Request Payload | Response Payload | HTTP Status | Description |
|---|---|---|---|---|---|
| `POST` | `/games` | `{"color": "WHITE" \| "BLACK" \| "RANDOM", "timeControl": {"initialMs": Long, "incrementMs": Long}?}` | `{"gameId": Long, "joinToken": UUID, "playerId": Long, "playerToken": UUID, "color": "WHITE" \| "BLACK", "timeControl": TimeControl?}` | `201 Created` / `400 Bad Request` | Creates a new game session. Allocates join token and host seat. Without `timeControl` the time is unlimited. The initial time has to be 1 to 180 minutes and the increment 0 to 60 seconds. |
| `POST` | `/games/join` | `{"token": "UUID"}` | `{"gameId": Long, "playerId": Long, "playerToken": UUID, "color": "WHITE" \| "BLACK", "timeControl": TimeControl?}` | `200 OK` / `404 Not Found` / `409 Conflict` | Claims the vacant seat in an existing lobby using the join token. |
| `GET` | `/games/{id}` | *None* | `{"id": Long, "fen": String, "pgn": String, "whitePlayerId": Long?, "blackPlayerId": Long?, "status": "WAITING" \| "ACTIVE" \| "FINISHED", "outcome": {"winner": "WHITE" \| "BLACK" \| null, "reason": GameEndReason}?}` | `200 OK` / `404 Not Found` | Queries current game state by ID. |

#### 2. Real-Time Protocol (WebSocket, Port 8080)

- **URI**: `/ws/game-session/{id}?playerToken={playerToken}&protocolVersion=2`
- **Versioning**: A missing `protocolVersion` means version 1. The server never sends version 2 message types to version 1 connections, and clients ignore types they do not know (ADR-010).
- **Authentication**: Validated at connection handshake. The query parameter `playerToken` must match the stored UUID for either the white seat or black seat for `id`. If mismatched or missing, the server closes the session with status `1008 POLICY_VIOLATION`.
- **Heartbeat**: The server pings every client every 20 seconds and closes connections that sent nothing, not even a pong, for 45 seconds.
- **Client to Server Messages (`ClientMessage`)**:
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.Move", "moveUci": "e2e4"}`
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.Resign"}` (version 2): Ends a running game as a loss, on either player's turn. Clients only send it after a `Snapshot`.
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.RequestTakeback"}` (version 2): Asks the opponent to take back the sender's last move. Clients only send it after a `Snapshot`.
  - `{"type": "xyz.daaren.cheesse.api.ClientMessage.RespondTakeback", "accept": true}` (version 2): Answers the open request of the opponent.
- **Server to Client Messages (`ServerMessage`)**:
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.GameStart"}`: Broadcast whenever a player connects and both colors are connected.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.Move", "fen": "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1", "startFen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", "movesUci": ["e2e4"], "clock": {"whiteMs": 181500, "blackMs": 180000, "running": "BLACK"}}`: Broadcast after a valid move, carrying the full move history. `clock` is `null` in unlimited games.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.Snapshot", "startFen": "...", "movesUci": ["e2e4"], "outcome": null, "opponentConnected": true, "opponentForfeitInMs": null, "timeControl": {"initialMs": 180000, "incrementMs": 2000}, "clock": {"whiteMs": 180000, "blackMs": 180000, "running": null}}` (version 2): The complete game, always the first message on a connection. Sent again to everyone when the clock starts. `opponentConnected` is `null` unless the game is active. Version 1 connections to a game with moves receive a `Move` with the full history instead.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.GameEnded", "outcome": {"winner": "BLACK", "reason": "CHECKMATE"}}` (version 2): Broadcast when the game finishes, after the final `Move` if a move ended it. `winner` is `null` for a draw.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.PlayerPresence", "color": "BLACK", "connected": false, "forfeitInMs": 60000}` (version 2): Broadcast in an active game when the last connection of a player closes, and with `"connected": true` when the player connects again.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.TakebackRequested", "by": "WHITE"}` (version 2): Broadcast when a player asks for a takeback, and sent to players who connect while the request is open.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.TakebackResolved", "accepted": true}` (version 2): Broadcast when the request is answered, or cancelled by a move, a disconnect or the end of the game. After `"accepted": true`, a `Move` with the shortened history follows.
  - `{"type": "xyz.daaren.cheesse.api.ServerMessage.Error", "message": "It is not your turn"}`: Unicast reply on illegal action (also `Illegal move: ...`, `Waiting for an opponent to join` and `Game is over: ...`).

#### 3. Lobby Links

```
https://cheesse.daaren.xyz/join#token=<uuid>&server=<url-encoded server URL>
```

- The data is in the fragment, which browsers do not send, so the host of the web client never sees the token.
- The scheme is that of the server, because browsers block insecure requests from a secure page.
- `join.html` forwards to the web client and keeps the fragment. The client removes it from the address after reading it.
- With the Android app installed, the link opens the app instead (intent filter for `/join` in the manifest). Android only does that without asking once the domain is verified, see 7.4.
- A link can name any server. Unless it is the configured one, the client asks before it contacts it.

#### 4. Database Interface (R2DBC, Port 5432)

- **Protocol**: Reactive Relational Database Connectivity (R2DBC) over TCP.
- **Data Store**: PostgreSQL running default schema `cheesse`. Non-blocking queries via Spring Data R2DBC repositories.
# 4. Solution Strategy

The solution strategy describes the fundamental decisions, architectural styles, and design patterns that govern Cheesse's implementation.

---

## 4.1 Fundamental Technology Decisions

| Requirement / Quality Goal | Strategic Choice | Rationale |
|---|---|---|
| Cross-Platform Consistency | **Kotlin Multiplatform (KMP) & Compose Multiplatform** | Enables sharing 100% of network DTOs, serialization logic, and chess business rules in `:shared`, as well as shared UI layouts and ViewModels in `:composeApp` across Desktop, Web, Android, and iOS. Eliminates code duplication across client platforms. |
| High Concurrency & Low Latency | **Spring Boot WebFlux & Spring Data R2DBC** | Traditional servlet containers allocate one thread per connection, which degrades under hundreds of long-lived WebSockets. WebFlux event-loop processing (Project Reactor) handles thousands of concurrent WebSocket connections and reactive PostgreSQL queries with minimal thread allocation. |
| Real-Time Bidirectional Streaming | **WebSockets via Ktor & Spring WebFlux** | HTTP polling incurs unacceptable latency and payload overhead for fast-paced chess matches. WebSockets offer sub-millisecond framing and immediate full-duplex transmission for move updates and match start notifications. |
| Modular Presentation Architecture | **Voyager ScreenModel & Material 3** | Voyager provides a lightweight, lifecycle-aware navigation abstraction tailored for Compose Multiplatform. ViewModels (`ScreenModel`) decouple business state management from UI rendering. A custom Material 3 theme (`CheesseTheme`) and shared components give every target the same look (ADR-008). |
| Cheat Resistance & Game Integrity | **Server-Authoritative Validation via `ChessEngineAdapter`** | Move legality, turn alternation, and board representation are verified authoritatively on the backend. Clients are never trusted with game rules; client-side move generation serves purely for interactive preview and drag responsiveness. |

---

## 4.2 Architectural Patterns & Paradigms

### 4.2.1 Multiplatform Code Sharing Architecture

Cheesse separates cross-platform responsibilities into three distinct Gradle modules:

```mermaid
graph TD
    Shared[":shared (Multiplatform)"]
    Server[":server (JVM Spring Boot)"]
    ComposeApp[":composeApp (Compose Multiplatform)"]
    AndroidApp[":androidApp (Native Android Shell)"]
    IosApp["iosApp (Native iOS Xcode Shell)"]

    ComposeApp -->|Depends on| Shared
    Server -->|Depends on| Shared
    AndroidApp -->|Wraps| ComposeApp
    IosApp -->|Embeds framework of| ComposeApp
```

- **`:shared`**: Houses common DTOs (`GameRequests.kt`, `GameResponses.kt`, `GameMoveMessage.kt`), constants (`SERVER_PORT`), and chess engine definitions.
- **`:composeApp`**: Implements shared Compose UI screens (`HomeScreen`, `GameScreen`, `SettingsScreen`), Voyager `ScreenModel` state machines, DI configurations (`AppDependencies.kt`), and client network services (`ChessServerService.kt`).
- **`:server`**: Dedicated reactive JVM backend responsible for persistence, validation, and real-time session routing.
- **Platform Shells (`:androidApp`, `iosApp`)**: Minimal native wrappers providing application entry points (`MainActivity` on Android, `MainViewController` on iOS).

### 4.2.2 Model-View-Intent (MVI) & Reactive UI Flow

The client user interface follows unidirectional data flow:
1. **Model**: Immutable view states (`HomeScreenModelApi.HomeUiState`, `GameScreenModelApi.GameState`) modeled as Kotlin data classes and exposed as `StateFlow`.
2. **View**: Declarative `@Composable` functions observing states via `collectAsState()` and rendering UI widgets accordingly.
3. **Intent / Event**: User gestures (drag, tap, button click) trigger explicit methods on the `ScreenModel` (`makeMove`, `showPosition`, `createGame`, `joinGame`).
4. **Side Effects**: Ephemeral one-shot occurrences (e.g., navigating to `GameScreen` upon match start) are emitted through buffered `SharedFlow` (`gameStartEvents`).

### 4.2.3 Layered Separation with Port/Adapter Pattern

To prevent tight coupling between WebSockets, REST, business rules, client UI, and persistence:
- **Shared Domain & Engine Adapter**: `ChessEngineAdapter` in `:shared` encapsulates the third-party `chess-core` library behind a clean domain interface (`applyMove`, `takeBack`, `activePlayerColor`, `getBoardState`, operating on a replayable `ChessGameHistory`), isolating third-party engine logic and domain types (`ChessPiece`, `ChessSquare`, `ChessMove`, `ChessGameResult`) from both server and client presentation layers.
- **Presentation Layer**: `GameController` (REST) and `GameSessionWebSocketHandler` (WebSocket). Handlers only interact with domain services.
- **Server Domain Layer**: `GameService` manages the game lifecycle and player token verification, `GamePlayService` decides what happens in a running game, and `GameStore` saves changes with optimistic locking.
- **Persistence Layer**: `GameRepository` manages non-blocking SQL queries and entity persistence (`GameEntity`).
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
# 6. Runtime View

The runtime view explains the dynamic behavior and interactions between Cheesse's building blocks during primary operating scenarios.

---

## 6.1 Scenario 1: Game Creation & Lobby Waiting

This scenario illustrates how a host player initiates a multiplayer game, obtains credentials, and establishes a WebSocket connection while waiting for an opponent.

```mermaid
sequenceDiagram
    autonumber
    actor Host as Host Player
    participant UI as HomeScreen UI
    participant Model as HomeScreenModel
    participant Service as ChessServerService
    participant Backend as GameController (:server)
    participant GS as GameService
    participant Repo as GameRepository
    participant DB as PostgreSQL
    participant WSHandler as GameSessionWebSocketHandler

    Host->>UI: Clicks "New Game", selects Color
    UI->>Model: createGame(colorPreference)
    Model->>Service: createGame(colorPreference)
    Service->>Backend: POST /games {"color": "..."}
    Backend->>GS: createGame(colorPreference)
    GS->>Repo: save(GameEntity(joinToken, white/black player))
    Repo->>DB: INSERT INTO games ...
    DB-->>Repo: Saved Game ID
    Repo-->>GS: Saved Game
    GS-->>Backend: CreatedGame(gameId, joinToken, playerId, playerToken, color)
    Backend-->>Service: 201 Created (CreateGameResponse)
    Service-->>Model: CreateGameResponse
    Model->>Service: connectToGameSession(gameId, playerToken)
    Service->>WSHandler: WebSocket Connect /ws/game-session/{id}?playerToken={token}&protocolVersion=2
    WSHandler->>GS: authenticateParticipant(gameId, playerToken)
    GS-->>WSHandler: AuthenticatedParticipant
    WSHandler->>WSHandler: Register connection
    WSHandler-->>Service: ServerMessage.Snapshot (no moves yet)
    Model->>UI: Update HomeUiState(waitingLobby = WaitingLobby(invite))
    UI-->>Host: Shows the join token and "Copy link"
```

---

## 6.2 Scenario 2: Opponent Joins & Match Starts

This scenario demonstrates the joining flow, mutual WebSocket presence detection, and game start event broadcast.

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Opponent
    participant GuestUI as Guest HomeScreen UI
    participant GuestModel as Guest HomeScreenModel
    participant GuestService as Guest ChessServerService
    participant Backend as GameController (:server)
    participant GS as GameService
    participant Repo as GameRepository
    participant DB as PostgreSQL
    participant WSHandler as GameSessionWebSocketHandler
    participant HostService as Host ChessServerService

    Guest->>GuestUI: Opens the lobby link, or enters link or joinToken
    GuestUI->>GuestModel: joinGame(input)
    opt The link names another server than the configured one
        GuestModel-->>Guest: "Switch server?"
        Guest->>GuestModel: answerUnknownServer(join = true)
        GuestModel->>GuestService: updateBaseUrl(server), which also saves it
    end
    GuestModel->>GuestService: joinGame(token)
    GuestService->>Backend: POST /games/join {"token": "..."}
    Backend->>GS: joinGame(token)
    GS->>Repo: assignWhitePlayer(...) or assignBlackPlayer(...)
    Repo->>DB: UPDATE games SET ... WHERE id = :id AND ..._id IS NULL
    DB-->>Repo: 1 row affected
    GS-->>Backend: JoinedGame(gameId, playerId, playerToken, color)
    Backend-->>GuestService: 200 OK (JoinGameResponse)
    GuestService-->>GuestModel: JoinGameResponse
    GuestModel->>GuestService: connectToGameSession(gameId, playerToken)
    GuestService->>WSHandler: WebSocket Connect /ws/game-session/{id}?playerToken={token}&protocolVersion=2
    WSHandler->>WSHandler: Register Guest connection
    WSHandler-->>GuestService: ServerMessage.Snapshot
    Note over WSHandler: Both colors are connected
    WSHandler-->>HostService: WebSocket Broadcast: ServerMessage.GameStart
    WSHandler-->>GuestService: WebSocket Broadcast: ServerMessage.GameStart
    HostService-->>GuestModel: gameStartEvents.emit(MultiplayerGameSession)
    GuestService-->>GuestModel: gameStartEvents.emit(MultiplayerGameSession)
    Note over GuestUI,Host: Both clients automatically push GameScreen(session)
```

- An unknown server is never contacted before the player agrees. Declining changes nothing.
- A link that is opened during a game waits. The player is asked whether to leave the game, and declining discards the link.
- An unknown token (`404`), a full game (`409`) and an invalid link are explained on the home screen.

---

## 6.3 Scenario 3: Real-Time Move Execution & Validation

This scenario details how a player makes a move on the board, how the server verifies it authoritatively, and how the new state is propagated.

```mermaid
sequenceDiagram
    autonumber
    actor Player as White Player
    participant UI as GameScreen UI
    participant Model as GameScreenModel
    participant Session as MultiplayerGameSession
    participant WSHandler as GameSessionWebSocketHandler
    participant GS as GamePlayService
    participant Engine as ChessEngineAdapter
    participant Repo as GameStore
    participant OpponentSession as Opponent MultiplayerGameSession

    Player->>UI: Drags the pawn from e2 to e4, or clicks both squares
    UI->>Model: makeMove("e2e4")
    Model->>Session: sendMove("e2e4")
    Session->>WSHandler: ClientMessage.Move("e2e4")
    WSHandler->>GS: executeMove(participant, "e2e4")
    GS->>Repo: update(gameId)
    Repo-->>GS: Current Game (status, FEN, history)
    Note over GS: Rejects the move if the game is WAITING or FINISHED
    GS->>Engine: activePlayerColor(fen)
    Note over GS,Engine: Checks if active color matches WHITE
    GS->>Engine: applyMove(history, "e2e4")
    Note over GS,Engine: Replays history, rejects with GameOver if the game already ended
    Engine-->>GS: ChessMoveResult.Success(newHistory, newFen, newPgn)
    GS->>Repo: GameChange(Success, updated game)
    Note over Repo: Saves with a version check. On a conflict it reloads and evaluates the move again
    Repo-->>GS: PlayerActionResult.Success
    GS-->>WSHandler: PlayerActionResult.Success(savedGame)
    WSHandler-->>Session: WebSocket Broadcast: ServerMessage.Move(newFen, startFen, movesUci)
    WSHandler-->>OpponentSession: WebSocket Broadcast: ServerMessage.Move(newFen, startFen, movesUci)
    Session->>Model: state emits the confirmed history
    OpponentSession->>Model: state emits the confirmed history
    Note over WSHandler: If the move finished the game, ServerMessage.GameEnded(outcome) follows
    Model->>UI: Renders updated piece positions, highlights, and flips turn
```

---

## 6.4 Scenario 4: Connection Loss & Automatic Reconnect

The connection drops while a game is running, for example because the server restarts or the network changes.

```mermaid
sequenceDiagram
    autonumber
    actor Player
    participant UI as GameScreen / LobbyCard
    participant Session as MultiplayerGameSession
    participant Conn as ReconnectingGameConnection
    participant WSHandler as GameSessionWebSocketHandler

    Conn--xWSHandler: Socket closes unexpectedly
    Conn->>Session: state = Reconnecting
    Session->>UI: "Reconnecting…", the board accepts no moves
    loop 1 s, 2 s, 4 s, 8 s, then every 10 s, each up to 25 % shorter
        Conn->>WSHandler: Connect with the same playerToken
    end
    WSHandler-->>Conn: ServerMessage.Snapshot
    Conn->>Session: state = Connected, Snapshot
    Session->>UI: The snapshot replaces the local history
    Note over Conn,WSHandler: If the server closes with 1008, the state becomes Closed(REJECTED).<br/>There is no further attempt and the player is led back to the menu
```

- If the **first** attempt fails, creating or joining the game fails with an error instead of retrying.
- Moves made without a connection are not queued. An optimistic move that never reached the server disappears with the `Snapshot`.
- `close()` (leaving the lobby or the game) ends the retries.

---

## 6.5 Scenario 5: Opponent Disconnects

```mermaid
sequenceDiagram
    autonumber
    participant Gone as Black (client)
    participant WS as WebSocket handler
    participant Presence as PlayerPresenceMonitor
    participant Timers as GameTimers
    participant GPS as GamePlayService
    participant White as White (client)

    Gone--xWS: Last connection closes, or is silent for 45 s
    WS->>Presence: playerDisconnected(game, BLACK)
    Presence->>Timers: start(BLACK_FORFEIT, 60 s)
    Presence-->>White: PlayerPresence(BLACK, connected = false, forfeitInMs)
    Note over White: "Disconnected · 1:00" counts down
    alt Black returns in time
        Gone->>WS: Connect
        WS->>Presence: playerConnects(game, BLACK)
        Presence->>Timers: cancel(BLACK_FORFEIT)
        Presence-->>White: PlayerPresence(BLACK, connected = true)
    else The grace period ends
        Timers->>Presence: forfeit(BLACK)
        Presence->>GPS: abandon(gameId, BLACK)
        GPS-->>Presence: White wins by ABANDONMENT
        Presence-->>White: GameEnded(outcome)
    end
```

- If the opponent is also gone when the grace period ends, nobody wins and the game stays `ACTIVE`.
- A player with several open tabs is only disconnected when the last one closes.
- If the game ends in another way, its timers are cancelled. A server restart forgets them.

---

## 6.6 Scenario 6: Resignation

```mermaid
sequenceDiagram
    autonumber
    actor Player as White Player
    participant UI as GameScreen UI
    participant Session as MultiplayerGameSession
    participant Coord as GameSessionCoordinator
    participant GPS as GamePlayService
    participant Opponent as Opponent MultiplayerGameSession

    Player->>UI: Flag button, back arrow or Android back gesture
    UI-->>Player: "Resign this game?"
    Player->>UI: Resign
    UI->>Session: resign()
    Session->>Coord: ClientMessage.Resign
    Coord->>GPS: resign(participant)
    GPS-->>Coord: GameEnded(Black wins by RESIGNATION)
    Coord-->>Session: ServerMessage.GameEnded(outcome)
    Coord-->>Opponent: ServerMessage.GameEnded(outcome)
```

- The client does not end the game itself. It waits for `GameEnded`.
- Without a connection, or on a server without protocol version 2, the dialog offers to leave the game instead.
- In a `WAITING` or `FINISHED` game the sender receives an `Error` and nothing changes.

---

## 6.7 Scenario 7: Clock of a Timed Game

```mermaid
sequenceDiagram
    autonumber
    participant White as White (client)
    participant Coord as GameSessionCoordinator
    participant Clocks as GameClockMonitor
    participant Timers as GameTimers
    participant GPS as GamePlayService
    participant Black as Black (client)

    Black->>Coord: Connects, both players are there for the first time
    Coord->>Clocks: start(game)
    Clocks->>GPS: startClock(gameId) saves turn_started_at
    Clocks->>Timers: start(CLOCK, White's remaining time)
    Coord-->>White: Snapshot(clock.running = WHITE), GameStart
    Coord-->>Black: Snapshot(clock.running = WHITE), GameStart
    White->>Coord: ClientMessage.Move
    Coord->>GPS: executeMove deducts the used time and adds the increment
    Coord->>Clocks: watch(game)
    Clocks->>Timers: start(CLOCK, Black's remaining time)
    Coord-->>White: Move(clock.running = BLACK)
    Coord-->>Black: Move(clock.running = BLACK)
    Note over Black: Does not move in time
    Timers->>Clocks: check(game)
    Clocks->>GPS: settle(gameId)
    GPS-->>Clocks: White wins on TIMEOUT
    Clocks-->>White: GameEnded(outcome)
    Clocks-->>Black: GameEnded(outcome)
```

- If the player with time left only has a king, the timeout is a draw.
- Clocks keep running while a player is disconnected.
- Between two messages the clients count down themselves. At 0:00 they wait for `GameEnded`.
- Timers are lost when the server restarts. The next connect checks the saved clock and either ends the game or starts the timer again.

---

## 6.8 Scenario 8: Takeback in an Online Game

```mermaid
sequenceDiagram
    autonumber
    participant White as White (client)
    participant Coord as GameSessionCoordinator
    participant Neg as TakebackNegotiator
    participant GPS as GamePlayService
    participant Black as Black (client)

    White->>Coord: ClientMessage.RequestTakeback
    Coord->>Neg: request(connection)
    Neg->>GPS: takebackObstacle(participant)
    GPS-->>Neg: None, White has a move to take back
    Neg-->>White: TakebackRequested(by = WHITE)
    Neg-->>Black: TakebackRequested(by = WHITE)
    Note over Black: "Allow takeback?" next to the board, which stays usable
    alt Black accepts
        Black->>Coord: ClientMessage.RespondTakeback(accept = true)
        Coord->>Neg: respond(connection, accept)
        Neg->>GPS: takeBack(gameId, WHITE)
        Neg-->>White: TakebackResolved(accepted = true)
        Neg-->>Black: TakebackResolved(accepted = true)
        Coord-->>White: Move with the shortened history
        Coord-->>Black: Move with the shortened history
    else Black declines
        Black->>Coord: ClientMessage.RespondTakeback(accept = false)
        Neg-->>White: TakebackResolved(accepted = false)
        Neg-->>Black: TakebackResolved(accepted = false)
    end
```

- If the opponent has already answered the move, both half-moves are removed. It is always the requester's turn afterwards.
- A new move, a disconnect of either player and the end of the game cancel the request with `TakebackResolved(accepted = false)`.
- The request is answered with `Error` if the requester has not moved yet, if a request is already open, or if the opponent is not connected or uses protocol version 1.
- Used time is not returned. The clock of the requester runs from the moment of acceptance.

---

## 6.9 Scenario 9: Local Pass-and-Play Gameplay

For local offline gameplay, no network activity occurs:

1. User clicks **"New local Game"** on `HomeScreen`.
2. `HomeScreenModel.createLocalGame()` instantiates an `OfflineGameSession`.
3. `OfflineGameSession` is initialized with an empty `ChessGameHistory` (standard opening FEN, no moves) and delegates move evaluation to `ChessEngineAdapter`.
4. When either player moves:
   - `GameScreenModel.makeMove(moveUci)` invokes `OfflineGameSession.sendMove(moveUci)`.
   - `OfflineGameSession.isTurnAllowed(color)` returns `true` regardless of turn color.
   - `chessEngineAdapter.applyMove(currentHistory, moveUci)` evaluates legality locally.
   - On success, the new `GameSessionState` triggers recomposition on `GameScreen`.
5. The undo button removes the last half-move from the history (`OfflineGameSession.undo()`), also after the end of the game. Position, captured pieces, result and repetition count follow from replaying the rest.
# 7. Deployment View

The deployment view describes the technical infrastructure, target platforms, container topologies, and distribution channels for Cheesse.

---

## 7.1 Infrastructure & Deployment Topology

Cheesse utilizes a hybrid architecture: a containerized, self-hostable reactive backend paired with client applications distributed across desktop, web, and mobile platforms.

```mermaid
graph TD
    subgraph Server Infrastructure [Server / Cloud Host]
        DockerEngine["Docker Engine / Compose"]
        subgraph Docker Environment
            PostgresContainer["PostgreSQL Container<br/>cheesse-postgres (Port 5432)"]
            PGData[("Volume: postgres-data")]
            PostgresContainer --- PGData
        end
        SpringApp["Spring Boot WebFlux Server<br/>JVM (Port 8080)"]
        SpringApp -->|R2DBC: localhost:5432/cheesse| PostgresContainer
    end

    subgraph Client Target Platforms
        WebClient["Web Browser (Wasm)<br/>GitHub Pages / Static CDN (Port 3000 Dev)"]
        DesktopClient["Desktop Application (JVM)<br/>macOS DMG / Linux DEB / Windows MSI"]
        AndroidClient["Android Device<br/>APK / Google Play"]
        IosClient["iOS Device / Simulator<br/>Xcode ComposeApp.framework"]
    end

    WebClient <-->|HTTP REST & WSS :8080| SpringApp
    DesktopClient <-->|HTTP REST & WSS :8080| SpringApp
    AndroidClient <-->|HTTP REST & WSS :8080| SpringApp
    IosClient <-->|HTTP REST & WSS :8080| SpringApp
```

---

## 7.2 Backend & Database Deployment

### 7.2.1 Database Container (`docker-compose.yml`)

The persistence tier runs as a PostgreSQL container (`cheesse-postgres`, port `5432`, database `cheesse`, persistent volume `postgres-data`, `pg_isready` healthcheck) defined in [`docker-compose.yml`](../../docker-compose.yml). The image tag is set there.

### 7.2.2 Backend Application Execution

The Spring Boot backend is compiled into a standalone executable JAR:

- **Build Command**: `./gradlew :server:bootJar`
- **Execution Command**: `java -jar server/build/libs/server-<version>.jar`
- **Environment Configuration**:
  - `DB_HOST`: Hostname of PostgreSQL instance (defaults to `localhost`).
  - `DB_PORT`: Database port (defaults to `5432`).
  - `DB_NAME`: Database name (defaults to `cheesse`).
  - `DB_USERNAME`: Database user (defaults to `postgres`).
  - `DB_PASSWORD`: Database password (defaults to `postgres`).
  - `SERVER_PORT`: HTTP/WebSocket listening port (defaults to `8080`).
- **Application Properties**: Like every Spring property, these can be passed as an argument (`--cheesse.game.disconnect-grace=30s`) or as an environment variable (`CHEESSE_GAME_DISCONNECTGRACE=30s`).

| Property | Default | Meaning |
|---|---|---|
| `cheesse.game.disconnect-grace` | `60s` | How long a disconnected player may stay away before losing the game |
| `cheesse.websocket.ping-interval` | `20s` | How often the server pings every client |
| `cheesse.websocket.idle-timeout` | `45s` | How long a client may send nothing, not even a pong, before its connection is closed |
| `cheesse.cleanup.interval` | `1h` | Time between two runs of the cleanup job. The first run is one minute after the start |
| `cheesse.cleanup.lobby-age` | `24h` | Age at which a lobby without an opponent is deleted |
| `cheesse.cleanup.game-age` | `24h` | Time without a move after which a running game is deleted |

---

## 7.3 Multiplatform Client Distribution

| Target Platform | Packaging Format | Build Command | Distribution Channel |
|---|---|---|---|
| **Desktop JVM** | Uber JAR, minified with ProGuard / Native installer (DMG, MSI, DEB) | `./gradlew :composeApp:packageReleaseUberJarForCurrentOS` | GitHub Releases / Direct Download |
| **Web (Wasm)** | Wasm executable + JS glue + HTML assets | `./gradlew :composeApp:wasmJsBrowserDistribution` | Static Web Host / GitHub Pages |
| **Android** | Signed APK / Android App Bundle (`.aab`) | `./gradlew :androidApp:assembleDebug` | Google Play Store / Sideloading |
| **iOS** | Static framework (`ComposeApp.framework`) | Xcode Archive via `iosApp.xcodeproj` | Apple TestFlight / App Store |

- **Release JAR**: ProGuard removes unused code, but does not obfuscate. Code that is only reached by reflection or service loading has to be kept in [`proguard-rules.pro`](../../composeApp/proguard-rules.pro). A successful build proves little, so start the JAR and play a local and an online game after changing dependencies or rules.
- **Icons**: All icons are generated from `composeApp/src/webMain/resources/favicon.svg`. The icons for the installers are next to `Main.kt` in `src/jvmMain/resources`.

## 7.4 Continuous Deployment

Every push to `main` runs [`deploy.yml`](../../.github/workflows/deploy.yml):

| Job | Runs on | Result |
|---|---|---|
| `build` | Linux | `./gradlew build`, then the server JAR, the unsigned APK and the web client as artifacts |
| `pages` | Linux, after `build` | Publishes the web client on GitHub Pages. The only job with write permissions |
| `desktop` | Linux, macOS and Windows | One release JAR per system |
| `ios` | macOS | The app for the simulator |

### Lobby Links in the Android App

Android only opens lobby links in the app without asking if `https://cheesse.daaren.xyz/.well-known/assetlinks.json` names the package `xyz.daaren.cheesse` and the SHA-256 fingerprint of the key that signed the app. The file is still missing, because there is no release key yet. It belongs in `composeApp/src/webMain/resources/.well-known/`, and `deploy.yml` already publishes hidden files. Until then, the links open the browser, unless the user allows them for the app in the Android settings.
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
# 9. Architecture Decisions (ADRs)

This section records significant architectural decisions (ADRs) made in Cheesse, capturing the context, options considered, decisions, and consequences.

---

## ADR-001: Kotlin Multiplatform & Compose Multiplatform for Cross-Platform UI

- **Status**: Accepted
- **Date**: 2026-09-03
- **Context**: Cheesse requires cross-platform execution on Desktop (JVM), Web (Wasm), Android, and iOS. Implementing distinct native frontends (SwiftUI, Jetpack Compose, React/TypeScript) would quadruple development and maintenance overhead.
- **Decision**: Adopt Kotlin Multiplatform (KMP) and Compose Multiplatform for common code, networking, and UI presentation across all 4 platforms.
- **Consequences**:
  - *Positive*: 100% of UI components, game models, and network serialization logic are shared.
  - *Positive*: Native performance and look-and-feel across all supported devices.
  - *Negative*: WebAssembly (Wasm) tooling requires modern browser support; iOS requires Xcode integration.

---

## ADR-002: Reactive Spring Boot WebFlux & Spring Data R2DBC

- **Status**: Accepted
- **Date**: 2026-09-03
- **Context**: Real-time chess matches require keeping hundreds or thousands of concurrent WebSocket connections open. Traditional blocking servlet threads (Tomcat, standard JDBC) consume excessive system memory and degrade under thread exhaustion.
- **Decision**: Build the `:server` backend using reactive Spring WebFlux and Spring Data R2DBC with Project Reactor and Netty.
- **Consequences**:
  - *Positive*: Ultra-low memory usage and high concurrency handling via Netty's event loop.
  - *Positive*: Asynchronous database I/O to PostgreSQL without blocking application threads.
  - *Negative*: Developers must adhere strictly to non-blocking patterns; no blocking libraries can be introduced.

---

## ADR-003: WebSocket Protocol for In-Game Synchronization

- **Status**: Accepted
- **Date**: 2026-09-03
- **Context**: Moves in a chess game require instant synchronization with minimal transport latency. Polling via HTTP REST introduces unnecessary network overhead and latency delays.
- **Decision**: Use WebSockets (`/ws/game-session/{id}?playerToken={token}`) for bidirectional in-game message dispatch, while retaining REST for stateless lobby operations (`/games`, `/games/join`).
- **Consequences**:
  - *Positive*: Sub-millisecond messaging overhead with full-duplex transmission.
  - *Positive*: Immediate server push for `GameStart`, move updates, and game over states.
  - *Negative*: Persistent connections require connection lifecycle tracking and keep-alive handling.

---

## ADR-004: Unified Multiplatform Chess Engine Abstraction via Shared `ChessEngineAdapter`

- **Status**: Accepted (Updated)
- **Date**: 2026-09-03 (Updated 2026-09-15)
- **Context**: In online and local chess, exposing third-party chess libraries (`chess-core`) directly across WebSocket handlers, screen models, and Compose UI composables tightly couples the entire application to third-party types (`Piece`, `Square`, `GameResult`). Furthermore, untrusted clients must not be trusted for move validation in multiplayer games, yet client UIs require rich board inspection (legal moves, piece positions, captured pieces, and game termination).
- **Decision**: Centralize chess engine operations behind a multiplatform `ChessEngineAdapter` interface (`DefaultChessEngineAdapter`) located in `:shared` with domain models (`ChessPiece`, `ChessPieceType`, `ChessSquare`, `ChessMove`, `ChessGameResult`, `ChessBoardState`). In `:server`, inject `ChessEngineAdapter` into `GameService` for authoritative validation. In `:composeApp`, inject it into `GameScreenModel` and `OfflineGameSession`, removing direct dependencies on `chess-core` from client modules.
- **Consequences**:
  - *Positive*: Total cheat immunity: illegal moves and turn violations are validated authoritatively on the backend.
  - *Positive*: Zero library leakage: Compose UI components and ScreenModels depend only on clean domain models.
  - *Positive*: Single source of truth: shared adapter handles move validation, board state extraction, and captured piece math for all platforms.
  - *Positive*: Unit testable: ScreenModels and backend services can be tested with fakes without executing full engine calculations.
  - *Positive*: Future engine replaceability: swapping `chess-core` for Stockfish or native engines only requires modifying `DefaultChessEngineAdapter`.

---

## ADR-005: Anonymous Token-Based Matchmaking & Authentication

- **Status**: Accepted
- **Date**: 2026-09-03
- **Context**: Requiring registration, email confirmation, and passwords imposes friction that discourages casual players from creating and joining games.
- **Decision**: Implement token-based anonymous authentication. A `joinToken` is public and shared out-of-band to claim a seat. A separate `playerToken` is kept private by each participant to authenticate WebSocket move submissions.
- **Consequences**:
  - *Positive*: Zero friction: matches can be created and joined in seconds.
  - *Positive*: High security: opponent cannot impersonate the other player or guess the 128-bit UUID `playerToken`.
  - *Negative*: If a user clears their browser cache or loses their session without saving the URL, recovering an ongoing match requires re-obtaining the token.

---

## ADR-006: Voyager Navigation & ScreenModel MVI State Management

- **Status**: Accepted
- **Date**: 2026-09-03
- **Context**: Standard Jetpack Compose navigation is Android-centric and cumbersome to configure across multiplatform targets (iOS, Desktop JVM, Wasm).
- **Decision**: Adopt Voyager navigation (`cafe.adriel.voyager`) and `ScreenModel` architecture coupled with Kodein DI.
- **Consequences**:
  - *Positive*: Unified multiplatform screen transitions, backstack management, and ViewModel lifecycles.
  - *Positive*: Clean unidirectional data flow (MVI) with reactive `StateFlow` bindings.
  - *Negative*: ScreenModels must be instantiated via Voyager's DI integration (`rememberScreenModel`).

---

## ADR-007: Persist and Replay Full Move History as the Game State

- **Status**: Proposed
- **Date**: 2026-10-25
- **Context**: `ChessEngineAdapter` operated on FEN strings only. Every call loaded the FEN into a fresh `chess-core` `ChessGame`, which discards all earlier positions, so threefold repetition could never be detected (risk R-02). The stored PGN was also wrong: it only contained the last move.
- **Options Considered**:
  1. Store the current FEN only (status quo): simple, but repetition is undetectable and the PGN is broken.
  2. Store the PGN and replay it via SAN: the column already exists, but existing rows hold broken PGN, `chess-core`'s `loadPgn` does not rebuild position history, and SAN parsing is more fragile than UCI.
  3. Store the start FEN plus the list of UCI moves and replay them for every engine call: needs two new columns and O(n) replay per call, but is exact and works from any start position.
  4. Keep a live `ChessGame` per game in memory: fast, but breaks on restart and with multiple server instances (see R-01).
- **Decision**: Use option 3. `ChessGameHistory(startFen, movesUci)` in `:shared` is the input to `applyMove` and `getBoardState`. The server persists it in `games.start_fen` and `games.move_history` (with `fen` and `pgn` kept as derived caches) and broadcasts it in `ServerMessage.Move` via the optional `startFen` / `movesUci` fields. Clients keep a `ChessGameHistory` instead of a FEN. The adapter rejects moves once the game is over (`ChessMoveResult.GameOver`) and reports no legal moves for finished games.
- **Consequences**:
  - *Positive*: Threefold repetition is detected on server and client; the server stops accepting moves after any draw.
  - *Positive*: PGN now contains the whole game for games starting from the standard position.
  - *Positive*: Backwards-compatible protocol: older clients ignore the new fields, and newer clients fall back to the FEN when talking to an older server.
  - *Negative*: Each engine call replays the game (see R-05), and `ServerMessage.Move` grows with game length.
  - *Negative*: Games already in progress at migration time only count repetitions from their position at migration, and their PGN only includes moves played since then.

---

## ADR-008: Use a Custom Cheesse Design System on Material 3 with a Bundled Font

- **Status**: Proposed
- **Date**: 2026-11-20
- **Context**: The client used the bare default `MaterialTheme`, with no dark mode and colors hardcoded in each screen (chess.com-style green board, black/white tints). Text used each platform's system font, so Android, iOS, desktop and web looked different (QS-06). The app had no visual identity beyond its cheese-crown logo.
- **Options Considered**:
  1. Keep the default Material theme and fix hardcoded colors locally: no new code, but no identity and no parity of typography.
  2. Use a third-party design system or UI kit: fast, but generic, and it adds a dependency that must support all four KMP targets.
  3. Build a small design system on top of Material 3: custom color schemes, typography, shapes and motion tokens in `ui/theme`, reusable components in `ui/components`, and a bundled OFL font (Nunito) in `composeResources/font`.
- **Decision**: Use option 3. `CheesseTheme` provides light and dark color schemes derived from the logo (following `isSystemInDarkTheme()`), Nunito typography, rounded shapes, and board colors through `LocalBoardColors`. Shared animation specs live in `Motion`. Screens use `CheesseButton`, `CheesseCard`, `CheesseDialog`, `SegmentedChoice` and the other components instead of styling Material widgets inline.
- **Consequences**:
  - *Positive*: Consistent look, typography and motion on every target, and dark mode support.
  - *Positive*: Colors and timings are changed in one place, and screens contain less styling code.
  - *Negative*: The four Nunito weights add roughly 530 KB to every client bundle (most noticeable for the web build).
  - *Negative*: Custom components must be kept in step with Material 3 updates.

---

## ADR-009: Persist Game Status and Outcome with Optimistic Locking

- **Status**: Accepted
- **Date**: 2026-12-26
- **Context**: Whether a game was over was recomputed by replaying its history. That cannot express results that are not on the board (resignation, timeout, abandonment), and without timestamps nothing could expire. `executeMove` also loaded, computed and saved the whole row without a lock, so two concurrent writes, or a join during a move, could overwrite each other.
- **Options Considered**:
  1. Pessimistic row locks (`SELECT ... FOR UPDATE`): simple semantics, but holds a transaction and a pooled connection while the engine replays the game.
  2. Optimistic locking with a `version` column and a bounded retry: no locks are held, and conflicts are rare because players alternate.
  3. An in-memory lock per game: fast, but does not protect against a second server instance (see R-01) or against queries outside the lock.
- **Decision**: Use option 2. `games` gets `status`, `winner`, `end_reason`, `created_at`, `updated_at` and `version`. State changes are pure functions evaluated by `GameStore.update`, which reloads and re-evaluates up to five times when the version check fails.
- **Consequences**:
  - *Positive*: Joins, moves and later server-side endings cannot overwrite each other.
  - *Positive*: Results that are not on the board can be stored, and old games can be found by age.
  - *Negative*: Custom update queries must maintain `status`, `updated_at` and `version` themselves.
  - *Negative*: Games that ended before the migration are stored as `ACTIVE` until someone tries to move or the cleanup job replays them.

---

## ADR-010: Version the WebSocket Protocol

- **Status**: Accepted
- **Date**: 2026-12-26
- **Context**: Reconnecting, resigning, clocks and presence need new messages. `ServerMessage` is a sealed class, so a client that receives an unknown `type` fails to decode it and loses the connection. An unknown `ClientMessage` makes the server close the connection. Web clients are cached and can be older than the server, and self-hosted servers can be older than the web client.
- **Options Considered**:
  1. Only ever add optional fields to existing messages: compatible, but new events would have to be squeezed into `Move`.
  2. A new endpoint per protocol version: a clean separation, but two handlers would have to share the games and their connections.
  3. The client announces its version as a query parameter, and the server filters what it sends.
- **Decision**: Use option 3. `protocolVersion=2` is part of the WebSocket URL, and a missing value means version 1. Every `ServerMessage` type declares the version that introduced it, and `GameConnection` drops newer types. From now on clients map unknown types to `ServerMessage.Unknown`. The `Snapshot` that every version 2 connection receives first proves to the client that the server speaks version 2; before that it only sends `Move`.
- **Consequences**:
  - *Positive*: Old and new clients can play against each other on the same server.
  - *Positive*: A (re)connecting client always receives the complete game.
  - *Negative*: Version 1 clients are not told about endings that are not on the board, such as a resignation. Their next move is answered with an error.

---

## ADR-011: Store Client Settings with Jetpack DataStore

- **Status**: Accepted
- **Date**: 2026-12-26
- **Context**: The server URL was only kept in memory, so every start began with the default address. It has to survive a restart on Android, iOS, desktop and in the browser.
- **Options Considered**:
  1. An own `expect`/`actual` storage (`SharedPreferences`, `NSUserDefaults`, a file, `localStorage`): no dependency, but four implementations to maintain and test.
  2. Jetpack DataStore Preferences: one API for all targets with asynchronous access and handling of corrupt data, but a further dependency.
- **Decision**: Use option 2 behind the `SettingsRepository` interface. Every platform only provides the place, and `AppDependencies` creates one store per process.
- **Consequences**:
  - *Positive*: New settings need no platform code.
  - *Positive*: Unreadable data is replaced by the defaults instead of crashing the app.
  - *Negative*: Settings are loaded asynchronously, so `ChessServerService` has to wait for them before the first request.
  - *Negative*: On the web, DataStore defaults to the session storage, so the store has to be created with `WebLocalStorage`.
# 10. Quality Requirements

This section details the quality tree and concrete quality scenarios evaluating how Cheesse satisfies its primary non-functional requirements.

---

## 10.1 Quality Tree

Cheesse's non-functional attributes are categorized based on ISO/IEC 25010:

```mermaid
graph TD
    QualityTree["Cheesse Quality Attributes"]

    QualityTree --> Performance["Performance Efficiency"]
    Performance --> Latency["Move Broadcast Latency (< 100ms)"]
    Performance --> Concurrency["High Concurrent WebSockets (> 1000)"]

    QualityTree --> Portability["Portability"]
    Portability --> CrossPlatform["Consistent UI on JVM, Web, Android, iOS"]
    Portability --> MultiTargetEngines["Target-Specific Ktor HTTP/WS Engines"]

    QualityTree --> Security["Security & Integrity"]
    Security --> CheatPrevention["Server-Authoritative Move Legality"]
    Security --> AuthProtection["Player Token Privacy (No Leakage)"]

    QualityTree --> Reliability["Reliability"]
    Reliability --> GracefulDegradation["WebSocket Connection Failures"]
    Reliability --> SchemaSafety["Atomic Matchmaking Seat Claiming"]

    QualityTree --> Maintainability["Maintainability"]
    Maintainability --> CodeSharing["Single Shared Kotlin Logic (:shared)"]
    Maintainability --> AutomatedTests["Integration Tests with Testcontainers"]
```

---

## 10.2 Quality Scenarios

| ID | Quality Attribute | Stimulus & Source | Environment | Expected Response | Measurement / Metric |
|---|---|---|---|---|---|
| **QS-01** | **Move Broadcast Latency** | Player executes a piece move on the client board. | Normal network conditions, 2 concurrent players connected via WebSockets. | The move is transmitted, validated by `ChessEngineAdapter`, persisted to PostgreSQL, and broadcast to the opponent. | Total roundtrip time from client move dispatch to opponent board update is `< 100ms`. |
| **QS-02** | **Cheat Resistance (Illegal Move)** | A compromised or modified client transmits an illegal UCI move (e.g., `e2e5` for a pawn). | Active multiplayer match. | Server rejects the move, leaves the board state unchanged, and emits a targeted `ServerMessage.Error`. | Zero invalid board states committed to the database; opponent receives no move broadcast. |
| **QS-03** | **Cheat Resistance (Turn Order)** | Black player transmits a move while it is White's turn to play. | Active multiplayer match. | Server rejects the move immediately before invoking the chess engine. | Response: `ServerMessage.Error("It is not your turn")`; match state unmodified. |
| **QS-04** | **Unauthorized WebSocket Connection** | An attacker attempts to connect to `/ws/game-session/{id}` with an invalid or empty `playerToken`. | Running server instance with active game sessions. | Handshake is rejected during authentication; socket connection is terminated immediately. | Connection closed with status `1008 POLICY_VIOLATION`. No game state leaked. |
| **QS-05** | **Race Condition on Lobby Joining** | Two players attempt to join the same single-slot game lobby simultaneously using the same `joinToken`. | Normal network, concurrent HTTP requests. | Relational database atomic query `assignBlackPlayer` (or `assignWhitePlayer`) with `WHERE ... IS NULL` allows exactly one player to claim the seat. | First player receives `200 OK`; second player receives `409 Conflict`. No corrupt game seats. |
| **QS-06** | **Cross-Platform Visual Parity** | A game is played between a Desktop JVM user and a Web Wasm user. | Cross-target deployment. | Both clients render the identical board position, piece glyphs, active turn indicator, and capture lists. | 100% visual and logical parity across targets. |
# 11. Risks and Technical Debt

This section outlines known technical risks, architectural trade-offs, and tracked technical debt in Cheesse, along with planned mitigation strategies.

---

## 11.1 Identified Technical Risks

| Risk ID | Risk Title | Severity | Impact | Mitigation Strategy |
|---|---|---|---|---|
| **R-01** | **In-Memory Session Registry (Horizontal Scaling Limit)** | Medium | `GameConnectionRegistry` keeps WebSocket connections in memory, and `GameLocks` orders the messages of a game in memory. If the backend is scaled horizontally across multiple instances behind a load balancer, two players in the same game connected to different backend instances cannot exchange messages. | Introduce a Redis Pub/Sub or RabbitMQ messaging broker to distribute WebSocket broadcasts across multiple backend nodes. |
| **R-02** | **Threefold Repetition Detection via FEN Alone** | Resolved | A FEN string does not capture earlier positions, so threefold repetition was never detected. | Resolved by ADR-007: games persist `start_fen` + `move_history` and the adapter replays the full history. Games started before the migration only count repetitions from the position they had at migration time. |
| **R-05** | **Full History Replay per Move** | Low | Every `applyMove` / `getBoardState` call replays the entire game, so cost grows linearly with game length. Measured on the desktop JVM, `applyMove` takes about 0.3 ms at ply 80 and 1.5 ms at ply 300. | If profiling shows a problem, cache a live `ChessGame` per game session inside the adapter layer. |
| **R-03** | **Unbounded Database Growth from Abandoned Lobbies** | Resolved | Lobbies that nobody joined and games that nobody finished remained in the `games` table indefinitely. | Resolved: `GameCleanupJob` deletes them after 24 hours. Finished games are kept on purpose. |
| **R-04** | **Reconnection & Network Flakiness** | Resolved | A brief network loss drops the WebSocket, and the client did not recover from it. | Resolved: `ReconnectingGameConnection` retries with exponential backoff and the same `playerToken`, and the server's `Snapshot` restores the game. Resuming after an app restart or page reload is not supported. |

---

## 11.2 Tracked Technical Debt

### 1. Draw Offer Protocol
- **Current State**: Players can resign, but they cannot agree on a draw.
- **Remediation Plan**: Add `ClientMessage.OfferDraw` / `AcceptDraw` variants to the shared message protocol.

### 2. Lobby Links Only Reach the Installed App on Android
- **Current State**: Lobby links open the web client. On Android they can open the app, but `assetlinks.json` is still missing, because it needs the fingerprint of the release key (issues 18 and 24). iOS needs a paid Apple account (issue 25).
- **Workaround**: The native apps accept a pasted link.
# 12. Glossary

This glossary defines the domain and technical terminology used throughout Cheesse's architecture and codebase.

---

## 12.1 Chess Domain Terminology

| Term | Definition |
|---|---|
| **FEN (Forsyth–Edwards Notation)** | A standard compact notation system for describing a particular board position of a chess game in a single line of text (e.g., piece placement, active color, castling availability, en passant target, halfmove clock, and fullmove number). |
| **PGN (Portable Game Notation)** | A standard plain text format for recording chess matches (both the moves and related metadata such as players, event, and result). |
| **UCI (Universal Chess Interface)** | An open communication protocol that represents moves using algebraic coordinate pairs indicating the starting and ending squares (e.g. `e2e4`, `g1f3`, or `e7e8q` for promotion). |
| **Checkmate** | A game position in which a player's king is under immediate attack (in check) and there is no legal move to escape the attack. Results in an immediate win for the attacker. |
| **Stalemate** | A game position in which the player whose turn it is to move has no legal moves and their king is not in check. Results in a draw. |
| **Threefold Repetition** | A rule stating that a game is drawn if the identical board position (including turn and castling/en-passant rights) occurs three times during the match. |
| **Promotion** | When a pawn reaches the eighth rank, it is converted to the player's choice of a Queen, Rook, Bishop, or Knight of the same color. |

---

## 12.2 Technical & Architectural Terminology

| Term | Definition |
|---|---|
| **Join Token** | A unique 128-bit UUID generated when a multiplayer lobby is created. Shared out-of-band by the host player so an opponent can claim the open seat. |
| **Lobby Link** | A URL of the web client whose fragment contains the join token and the address of the server. |
| **Player Token** | A private 128-bit UUID issued exclusively to an authenticated participant (Host or Guest). Required as a query parameter when connecting to the match WebSocket to prevent unauthorized move injection. |
| **Kotlin Multiplatform (KMP)** | A technology developed by JetBrains enabling developers to write single-source Kotlin logic that compiles to multiple targets (JVM, JavaScript, Wasm, iOS native, Android). |
| **Compose Multiplatform** | A declarative UI toolkit for Kotlin, extending Google's Jetpack Compose to Desktop, Web (Wasm), Android, and iOS. |
| **Spring WebFlux** | The non-blocking reactive web framework introduced in Spring Framework 5, built on Project Reactor and Netty. |
| **R2DBC** | Reactive Relational Database Connectivity. A non-blocking API specification for relational databases in asynchronous, event-driven architectures. |
| **Voyager** | A multiplatform navigation library for Compose supporting tabs, bottom sheets, screens, transitions, and `ScreenModel` lifecycle management. |
| **ScreenModel** | Voyager's multiplatform equivalent of Android's `ViewModel`, managing screen-scoped coroutine lifecycles and reactive states. |
| **Kodein DI** | A lightweight, fast multiplatform dependency injection framework for Kotlin. |
| **ChessEngineAdapter** | A multiplatform domain port/adapter in `:shared` isolating third-party chess library operations (`chess-core`) from the server, client ViewModels, and Compose UI layers. |
