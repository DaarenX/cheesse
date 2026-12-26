# 09: Time controls: selection and clock display

**Type**: feature · **Module**: `composeApp` · **Depends on**: 08

## Requirements
- [x] The "New online game" dialog offers Unlimited (default), 3+2, 5+0, 10+0 and 15+10
- [x] The choice is sent as `timeControl`. If the response contains none (older server), the client treats the game as unlimited.
- [x] Each `PlayerBar` shows the remaining time in timed games, in portrait and landscape. Unlimited games look the same as today.
- [x] The display counts down locally between server messages and is corrected by every `ClockState`
- [x] Below 10 seconds, show tenths and use the theme's error color
- [x] At 0:00 the client waits for the server's `GameEnded`. It never decides a timeout itself.
- [x] The game-over dialog says "on time"

## Implementation notes
- Count down with a monotonic `TimeSource`, not wall-clock time, so device clock differences do not matter.
- Put formatting and countdown calculation in pure functions. Only the text should recompose on each tick, not the board.
- Five options may not fit one `SegmentedChoice` row on a phone. Check at 360 dp width and wrap if needed.
- Use digits of equal width so that the time does not jitter.

## Tests
Formatting (hours, minutes, tenths, zero), countdown for the running and the paused side, correction by a new `ClockState`, and the selected preset reaching `ChessServerService.createGame`.
