---
name: bug-triage-and-fix
description: Reproduce a Cheesse bug with a failing test (server integration test or shared commonTest), find the cause along the REST/WebSocket call path, then fix. Use for bug reports, failing tests, or broken multiplayer sync/move validation.
---

# Bug Triage and Fix

## 1. Reproduce with a failing test

**Server (REST / WebSocket / persistence)** — add a test in `server/src/test/kotlin/xyz/daaren/cheesse/` that extends `ServerIntegrationTest` (`@SpringBootTest` with Testcontainers Postgres, so Docker must be running).
- HTTP: `api` (`GameApi`), e.g. `api.startGame()`.
- WebSocket: `connect(gameId, playerToken)` returns a `TestSocket` that collects every message.

```bash
./gradlew :server:test --tests "xyz.daaren.cheesse.GameAuthIntegrationTest.<test name>"
```

**Chess logic / serialization** — add a test in `shared/src/commonTest/`, e.g. next to `xyz.daaren.cheesse.domain.chess.ChessEngineAdapterTest`:
```bash
./gradlew :shared:jvmTest --tests "xyz.daaren.cheesse.domain.chess.ChessEngineAdapterTest"
```

**Client state** — `composeApp/src/commonTest/` (`GameSessionTest`, `GameScreenModelTest`), run with `./gradlew :composeApp:jvmTest`.

**Manual**: `docker compose up -d && ./gradlew :server:bootRun`, then hit `http://localhost:8080` or `ws://localhost:8080/ws/game-session/{id}?playerToken={token}&protocolVersion=2`.

## 2. Find the cause

Call paths:
- REST: `GameController` → `GameService` → `GameRepository` (errors mapped by `GameExceptionHandler`).
- WebSocket: `GameSessionWebSocketHandler` authenticates via `GameSessionAuthenticator`, then passes messages to `GameSessionCoordinator`, which calls `GamePlayService.executeMove`, which checks status, turn and legality via `ChessEngineAdapter` and persists through `GameStore.update`. The coordinator turns results into broadcasts, replies or a close.
- Live connections are tracked in memory per game (`GameConnectionRegistry`), so they are lost on restart and not shared across instances.

Moves are UCI strings (`e2e4`); board state is FEN.

## 3. Fix and verify

Make the targeted test pass, then run `./gradlew build`.
