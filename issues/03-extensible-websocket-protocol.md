# 03: Make the WebSocket protocol extensible and send a snapshot on connect

**Type**: feature · **Module**: `shared`, `server`, `composeApp` · **Depends on**: 02

## Context
Issues 05 to 09 and 15 need new messages. Today that would break deployed clients:
- `ServerMessage` is a sealed class. An unknown `type` makes `receiveDeserialized()` throw in `ChessServerServiceImpl`, the `catch` swallows it, and the connection ends silently. `ignoreUnknownKeys` does not help, because it only covers fields.
- An unknown `ClientMessage` makes the server close the connection with 1007.
- A (re)connecting player receives no game state, only `GameStart`.

Three server defects block the same work:
- `notifyGameStartIfReady` counts sessions, so one player with two tabs starts the game alone.
- When both players connect at the same moment, each connect sees two sessions and `GameStart` is broadcast twice (found by the tests of issue 01).
- `broadcastToGame` calls `session.send` separately for each message. Later issues also send from timers, so sends could overlap on one session.

## Requirements
Versioning:
- [x] Add `PROTOCOL_VERSION = 2` to `shared`. Clients send `protocolVersion=2` as a query parameter on the WebSocket URL; the server treats a missing value as 1.
- [x] The server never sends message types introduced from now on to version 1 connections. New optional fields on existing messages are fine for both.
- [x] Clients ignore unknown server messages instead of disconnecting: add `ServerMessage.Unknown` through `polymorphicDefaultDeserializer` in the client's `Json`.
- [x] A client only sends new `ClientMessage` types after it has received a `Snapshot`, which proves that the server speaks version 2.

New server messages (version 2):
- [x] `Snapshot(startFen, movesUci, outcome: GameOutcome? = null)`, sent to the connecting session first, before any `GameStart`
- [x] `GameEnded(outcome: GameOutcome)`, broadcast when a game finishes, after the final `Move`

Version 1 connections that join a game with moves get a normal `Move` message with the full history instead of a `Snapshot`.

Server connection handling:
- [x] Track connections per game as objects holding session, participant and protocol version
- [x] Send `GameStart` when **both colors** are connected
- [x] Give each connection one outbound queue (for example a Reactor `Sinks.Many`) drained by a single `session.send`. Handle concurrent emits explicitly.

Client:
- [x] `MultiplayerGameSession` applies `Snapshot` and `Move` to its history and exposes the outcome. `GameScreenModel` shows a server outcome even when the board itself is not final.
- [x] `ChessServerService` uses `MutableSharedFlow(replay = 1)`, so once more message types exist, a late subscriber can miss the last `Move`. Keep the game state in a `StateFlow` instead of relying on replay.
- [x] `GameDialogs.kt` can show every `GameEndReason`

## Implementation notes
- `GameSessionWebSocketHandler.kt` is 259 lines with a very long `handle`. Extract the connection registry and message handling into their own classes first, without changing behaviour.
- Keep `type` names unchanged: they are the fully qualified class names, so do not move or rename existing message classes.

## Tests
- `shared` or client: an unknown message type decodes to `Unknown`; existing messages still encode to the same JSON
- Server: a version 2 client gets `Snapshot`; a version 1 client never receives a new type; two sessions of the same player do not trigger `GameStart`; checkmate produces `Move`, then `GameEnded`

## Docs
arc42 chapters 3, 5, 6 and 8, plus an ADR for protocol versioning.
