# 13: Show the move history and browse past positions

**Type**: feature · **Module**: `shared`, `composeApp` · **Depends on**: none

## Context
**Decision**: browsing is read-only and affects only the own view. Taking moves back follows in issues 14 and 15.

## Requirements
Move list:
- [x] Show all moves in standard notation (SAN), numbered in pairs, for local and online games
- [x] Landscape: in the side panel between the two player bars. Portrait: a single horizontally scrolling row that does not shrink the board noticeably.
- [x] The list follows the newest move, and the displayed move is highlighted

Browsing:
- [x] Clicking a move shows the position after it, with last-move highlight, check highlight and captured pieces for that position
- [x] Buttons for first, previous, next and latest. On desktop and web, also the left and right arrow keys.
- [x] No moves can be made while a past position is shown
- [x] If a new move arrives while browsing, the view stays where it is and "latest" is visibly marked
- [x] The game-over dialog does not reappear while browsing
- [x] Browsing also works after the game has ended

## Implementation notes
- The full history is already on the client as `ChessGameHistory`. A past position is `getBoardState` for the first *n* moves, so no protocol change is needed.
- Add the SAN list to `ChessBoardState` in `DefaultChessEngineAdapter`. `chess-core`'s `getPgn()` returns the SAN moves separated by spaces, without move numbers.
- Keep the viewed ply in `GameScreenModel`, separate from the live history. `makeMove` must always act on the live history.
- `piecePlacements` animates from `lastMove`. When stepping backwards, that would replay the previous move, so show backward steps and jumps without a glide.
- Games may start from another FEN than the standard one (older servers send no history). Number moves according to the start FEN, including black moving first.

## Tests
SAN list (capture, castling, promotion, check, mate, custom start FEN); `GameScreenModel`: step back and forward, no legal moves while browsing, a new move while browsing, return to latest.

## Docs
arc42 chapter 5.

## Status
Done. Castling that gives check is shown without the `+`, because `SanUtils.moveToSan` in `chess-core` returns early for castling.
