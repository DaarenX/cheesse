# 08: Time controls: server clock

**Type**: feature · **Module**: `shared`, `server` · **Depends on**: 02, 03

## Context
**Decision**: the creator picks a preset or unlimited time. Clocks exist only in online games, and the server is the only timekeeper.

## Requirements
API:
- [x] Add `@Serializable data class TimeControl(val initialMs: Long, val incrementMs: Long)` to `shared`
- [x] Add optional `timeControl: TimeControl? = null` to `CreateGameRequest`, `CreateGameResponse`, `JoinGameResponse` and `Snapshot`. `null` means unlimited, so existing clients keep working.
- [x] Return 400 unless the initial time is 1 to 180 minutes and the increment 0 to 60 seconds
- [x] Add `ClockState(whiteMs, blackMs, running: PlayerColor?)` as an optional field on `Move` and `Snapshot`

Behaviour:
- [x] White's clock starts when both players are connected for the first time
- [x] Each accepted move deducts the elapsed time from the mover, adds the increment and starts the opponent's clock
- [x] When a clock reaches zero, the server ends the game without waiting for a message: `TIMEOUT`, the opponent wins, `GameEnded` is broadcast
- [x] If the opponent has only a king left, a timeout is a draw (`winner = null`, reason `TIMEOUT`)
- [x] A move that arrives after the flag has fallen counts as a timeout, even if the timer has not fired yet
- [x] Clocks keep running while a player is disconnected
- [x] After a server restart, a game whose time ran out in the meantime ends on the next connect or move

## Implementation notes
- Persist the time control, both remaining times and `turn_started_at`. Compute elapsed time from these instead of ticking in the database.
- Inject a `java.time.Clock` so tests do not need real waiting.
- Timers must be cancelled or ignored when the game ends, and go through the locking from issue 02.
- Detect "only a king left" through `ChessEngineAdapter.getBoardState`, not `chess-core` directly.

## Tests
Validation; deduction and increment; automatic timeout for both colors; the king-only draw; a late move; an unlimited game never times out; an expired game after a restart; requests without `timeControl`.

## Docs
arc42 chapters 3, 5, 6 and 8, plus technical debt item 1 in chapter 11.
