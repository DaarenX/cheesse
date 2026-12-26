# 01: Cover existing server behaviour with tests

**Type**: test · **Module**: `server` · **Depends on**: none

## Context
`GameAuthIntegrationTest` and `GameRepetitionIntegrationTest` cover create/join, token auth, `GameStart` and threefold repetition. Most error paths have no test, and issues 02 to 10 rework exactly this code.

## Scope
Add tests for behaviour that exists today. Keep new test classes small and grouped by topic, and reuse `WebSocketTestSupport.kt`. Extend it with a listener that collects **all** messages: `FirstMessageListener` only exposes the first one.

REST:
- [ ] `GET /games/{id}` returns 200 with the current state after a move, and 404 for an unknown id
- [ ] `POST /games/join` returns 404 for an unknown token and for a token that is not a UUID
- [ ] `POST /games` returns 400 for an unknown color
- [ ] Two concurrent joins on one lobby: exactly one gets 200, the other 409

WebSocket:
- [ ] A legal move is broadcast to both players with `fen`, `startFen` and `movesUci`
- [ ] An illegal move and a move out of turn send `Error` to the sender only, and the connection stays usable
- [ ] A malformed payload closes with 1007
- [ ] A missing token and a token from another game close with 1008
- [ ] A non-numeric game id in the path closes with 1007
- [ ] After checkmate, further moves are answered with a "Game is over" error

## Out of scope
Changing production code. If a test exposes a bug, report it and record it as a new issue instead of asserting the wrong behaviour. A coverage tool or threshold is also out of scope.

## Done when
All cases above have a passing test. For each group, break the production code once locally to confirm that the tests can fail.
