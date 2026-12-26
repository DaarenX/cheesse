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
