# 14: Take back moves in local games

**Type**: feature · **Module**: `composeApp` · **Depends on**: 13

## Requirements
- [x] Local games show an undo action that removes the last move, one half-move per press, back to the start position
- [x] It is disabled when there is nothing to undo, and not shown in online games
- [x] Undo also works after the game has ended: the result disappears and play continues
- [x] Undo while browsing a past position returns to the live position first and removes nothing
- [x] Captured pieces, check highlight, last move and move list match the new position
- [x] Repetition detection only counts the remaining moves

## Out of scope
Redo.

## Implementation notes
`OfflineGameSession` owns the history, so add the operation there: drop the last entry of `movesUci`. The other values follow from the replay. Do not add an unsupported method to `MultiplayerGameSession`; model it as an optional capability of the session.

## Tests
Undo after a normal move, capture, castling and promotion; at the start position; after checkmate; repetition count after an undo.
