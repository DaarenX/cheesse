# 11: Fix pieces getting stuck after a trackpad drag

**Type**: bug · **Module**: `composeApp` · **Depends on**: none (verification needs a Mac)

## Problem
Reported by the maintainer, **only with a Mac trackpad**, in both the desktop (JVM) and web client: pick up a piece, drag it to a square and release. The piece stays exactly where it was released and is not placed on the square. It stays there even after another piece is moved.

The bug was first noted in June 2026. The drag code was rewritten in November (`fc0a5c2`), and it is not known whether the bug still occurs since then.

## Analysis so far (from reading the code, not reproduced)
- `BoardPiece` stores the drag distance in `drag` and only resets it in `onDragEnd` and `onDragCancel`. A stuck piece means neither ran.
- In Compose 1.10.3, once `onDragStart` has run, `detectDragGestures` skips both callbacks in only two cases: the `pointerInput` coroutine is cancelled (key change, modifier removed, node disposed), or the release event never reaches the node.
- The old code had the same weakness, so the rewrite may not have fixed it.
- `BoardPiece` is keyed by square. A leftover offset would therefore also apply to the next piece on that square.

## Requirements
- [ ] However a drag ends, the piece ends on its original or its new square, never in between
- [ ] Cancellation of the gesture coroutine resets `drag`, `dragging` and the board's `selected` state
- [ ] Starting a drag, or a pointer event without a pressed button, ends any earlier drag that is still open
- [ ] Mouse and touch dragging behave as before

## Approach
1. If a Mac is available, reproduce the bug on current `main` and log pointer events (type, pressed, consumed, position) to see which of the two cases applies.
2. Write a failing test for "gesture ends without a callback". If a Compose UI test is too costly to set up, move the drag state into a plain class and test that.
3. Prefer one owner for the active drag, in `BoardInteractionState`, over independent state in every piece. This also prepares issue 12.

## Done when
Tests cover both cases, and the maintainer has confirmed the fix with a Mac trackpad on desktop and web. Without that confirmation, leave the issue open and say so.
