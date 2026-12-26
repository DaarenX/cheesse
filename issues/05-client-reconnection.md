# 05: Reconnect the client automatically

**Type**: feature · **Module**: `composeApp` · **Depends on**: 03, 04

## Context
When the socket drops, `ChessServerServiceImpl` prints the stack trace and stops. The `updates` flow neither fails nor completes, so the user sees a frozen board or waits in a lobby forever. The failure path in `HomeScreenModel.startWaitingForOpponent` is never reached in production. This resolves arc42 risk R-04.

## Requirements
- [x] Expose a `StateFlow<ConnectionState>` on the connection: `Connecting`, `Connected`, `Reconnecting`, `Closed(reason)`
- [x] After an unexpected drop, retry with the same `playerToken` and exponential backoff: 1 s doubling to at most 10 s, with jitter, until it succeeds or `close()` is called
- [x] Do not retry after close code 1008 (token rejected or game gone). Show an error and offer the way back to the menu.
- [x] If the **first** connection attempt fails, report it as an error for create and join instead of retrying silently
- [x] After reconnecting, the `Snapshot` replaces the local history, including optimistic moves the server never received
- [x] While not `Connected`, the board accepts no moves and nothing is queued for later sending
- [x] `GameScreen` shows an unobtrusive "Reconnecting…" banner, and the lobby card shows the same state
- [x] When the server answers a move with `Error`, the optimistic move is rolled back to the last confirmed history. Today `Error` messages are ignored in a running game.

## Out of scope
Resuming a game after an app restart or page reload.

## Implementation notes
Keep the retry policy in its own class, independent of Ktor, so it can be tested with virtual time. Rethrow `CancellationException` in every `catch`.

## Tests
- Backoff sequence, stop on `close()`, no retry on 1008
- A snapshot after reconnecting replaces an unconfirmed move
- An `Error` rolls back the optimistic move
- `HomeScreenModel` leaves the loading state when the first connection fails

Manual: stop and restart the server during a game. Both clients recover and can continue playing.

## Docs
arc42 chapters 6, 8 and 11 (mark R-04 resolved).
