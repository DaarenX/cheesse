# 04: Close the WebSocket when leaving a lobby or game

**Type**: bug · **Module**: `composeApp` · **Depends on**: none

## Problem
`ChessServerServiceImpl.connectToGameSession` launches the socket in `repositoryScope`, and nothing can stop it: `GameSessionConnection` has no `close`. `HomeScreenModel.cancelWaiting()` only cancels the waiting job, so the server still sees the host as connected. The same happens when a player leaves `GameScreen`.

## Requirements
- [x] `GameSessionConnection` gets a `close()` that ends the socket with a normal close (1000) and is safe to call twice
- [x] `cancelWaiting()` closes the connection, for the host and for a player who joined and is waiting
- [x] Cancelling while the create or join request is still running must not leave a socket open once it completes
- [x] Leaving an online game disposes `GameScreenModel` and closes the connection
- [x] `HomeScreenModel.onDispose` closes a connection that is still waiting, but **not** one already handed to `GameScreen`

## Out of scope
Deleting the lobby on the server. Issue 10 removes it.

## Tests
In `HomeScreenModelTest` and `GameScreenModelTest`, with a fake connection that records `close()`: cancelling a lobby, cancelling during the request, leaving a game, and the handover to `GameScreen` staying open.

Manual: start the server, create a lobby, cancel it. The server logs `WebSocket disconnected` immediately.
