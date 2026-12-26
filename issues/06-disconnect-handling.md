# 06: Handle disconnected players: notice, then forfeit

**Type**: feature · **Module**: `server`, `shared`, `composeApp` · **Depends on**: 02, 03, 05

## Context
The server only logs a disconnect. The opponent is not told and waits forever.

**Decision**: the opponent sees a notice with a countdown. A player who does not return within the grace period loses.

## Requirements
Server:
- [x] Add version 2 message `PlayerPresence(color, connected, forfeitInMs: Long? = null)`, broadcast when a player's **last** connection in an `ACTIVE` game closes and when they return
- [x] The grace period is configurable as `cheesse.game.disconnect-grace`, default 60 s
- [x] When it expires, the game becomes `FINISHED` with `ABANDONMENT`, the connected opponent wins, and `GameEnded` is broadcast
- [x] If the opponent is also disconnected at that moment, nobody wins and the game stays `ACTIVE`. Issue 10 cleans it up.
- [x] Reconnecting cancels the timer. A timer must do nothing if the game has already ended.
- [x] Detect dead connections: ping every 20 s and close a session that has sent nothing, including pongs, for 45 s
- [x] `Snapshot` includes the opponent's current presence as optional fields

Client:
- [x] The opponent's `PlayerBar` shows "Disconnected" with a countdown, and returns to normal on reconnect
- [x] The game-over dialog says "by abandonment"

## Implementation notes
- Timers live in memory and are lost on a server restart. That is acceptable, see issue 10.
- Do not block: use coroutines or Reactor for timers and pings. Bind their scope to the application lifecycle.
- Finish the game through the status and locking logic from issue 02, so that it cannot race with a move.

## Tests
Server integration tests with a short grace period: forfeit after expiry, reconnect in time, both disconnected, closing one of two tabs is not a disconnect, checkmate before expiry. Client: presence state in `GameScreenModel`.

## Docs
arc42 chapters 3, 6, 7 (configuration) and 8.
