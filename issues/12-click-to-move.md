# 12: Make moves by clicking or tapping

**Type**: feature · **Module**: `composeApp` · **Depends on**: 11 (same code)

## Requirements
- [ ] Clicking an own movable piece selects it and shows the same highlight and move hints as dragging
- [ ] Clicking a hinted square plays the move, and the piece glides there with the normal move animation
- [ ] Clicking another own movable piece switches the selection
- [ ] Clicking the selected piece again, or any other square, clears the selection
- [ ] A promotion opens the existing dialog. Dismissing it leaves the position unchanged.
- [ ] Castling works by clicking the king and its target square
- [ ] The selection clears when the position changes, for example through an opponent's move
- [ ] Dragging still works, including directly after a click selection

## Implementation notes
- Reuse `resolveDrop` (`DropDecision.kt`) for the move decision, and rename it if "drop" no longer fits. Keep the click logic in a pure function: selection + clicked square + legal moves → new selection or move.
- Handle clicks on the whole board, not per piece, because empty squares and opponent pieces are valid targets. Convert coordinates with the helpers in `BoardGeometry.kt` and respect board rotation.
- Set `localDrop` only for drags. A clicked move must animate from its origin square.
- The mouse drag threshold is tiny (0.125 dp), so a slightly moved click arrives as a drag. A drag released on its own square must count as a click.

## Tests
Unit tests for the pure function: select, switch, deselect, legal target, illegal target, capture, promotion, castling. Coordinate conversion for both rotations.
