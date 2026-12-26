# 07: Resign an online game

**Type**: feature · **Module**: `shared`, `server`, `composeApp` · **Depends on**: 02, 03

## Requirements
Server and protocol:
- [ ] Add `ClientMessage.Resign` (a `data object`)
- [ ] The game becomes `FINISHED` with `RESIGNATION`, the opponent wins, and `GameEnded` is broadcast to both players
- [ ] Resigning is allowed on either player's turn
- [ ] Resigning a `WAITING` or `FINISHED` game returns an `Error` to the sender and changes nothing

Client:
- [ ] Online games show a resign action in the top bar with a confirmation dialog ("Resign this game?"). It is only enabled while the game runs and the client is connected to a version 2 server.
- [ ] Pressing back during a running online game opens the same dialog instead of leaving silently. Check the Android system back gesture too.
- [ ] After a resignation, both players see the game-over dialog with "by resignation" and cannot move

## Out of scope
Draw offers, and resigning in local games.

## Implementation notes
Use the existing `CheesseDialog` and `CheesseButton`. Follow the source and licence of the existing Material Symbols icons for a flag icon, and add it to `preloadedIcons` in `PieceIcons.kt`.

## Tests
- Server: resign on own and on opponent's turn, before the opponent joined, after the end, and moves after a resignation are rejected
- Client: `GameScreenModel` sends `Resign`, shows the outcome and exposes no legal moves afterwards

## Docs
arc42 chapters 3 and 6, and the resignation half of technical debt item 2 in chapter 11.
