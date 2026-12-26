# 02: Persist game status and result

**Type**: feature · **Module**: `server`, `shared` · **Depends on**: none (01 recommended first)

## Context
The `games` table has no status. Whether a game is over is recomputed by replaying its history, which cannot express results that are not on the board (resignation, timeout, abandonment). There are no timestamps either, so nothing can expire.

Two related defects in `GameService.executeMove`:
- It loads the row, computes, then `save`s the **whole** row without a lock. Two concurrent writes can overwrite each other, including a join that lands between load and save.
- It never checks that an opponent has joined, so a host playing white can move in an empty lobby.

## Requirements
- [ ] In `shared` (`api/`), add `@Serializable enum GameEndReason { CHECKMATE, STALEMATE, THREEFOLD_REPETITION, FIFTY_MOVE_RULE, INSUFFICIENT_MATERIAL, RESIGNATION, TIMEOUT, ABANDONMENT }` and `@Serializable data class GameOutcome(val winner: PlayerColor?, val reason: GameEndReason)`. `winner == null` means a draw.
- [ ] In `shared`, map a finished `ChessGameResult` to a `GameOutcome`.
- [ ] Add columns to `games`: `status` (`WAITING`, `ACTIVE`, `FINISHED`), `winner`, `end_reason`, `created_at`, `updated_at`, `version`.
- [ ] Transitions: create → `WAITING`; successful join → `ACTIVE`; a move that ends the game → `FINISHED` plus outcome, in the same write as the move.
- [ ] `executeMove` rejects moves in `WAITING` (reply with an `Error`) and in `FINISHED` (existing `GameOver` behaviour).
- [ ] Concurrent writes cannot be lost. Use optimistic locking with `@Version` and retry a bounded number of times by reloading and re-evaluating.
- [ ] `GameResponse` gains optional `status` and `outcome`.

## Implementation notes
- `schema.sql` runs on every start, so every statement must be idempotent. Follow the existing `start_fen` pattern: add nullable, backfill where `NULL`, then set default and `NOT NULL`.
- Backfill: both players set → `ACTIVE`, otherwise `WAITING`; timestamps → `now()`; version → `0`. SQL cannot detect legacy games that already ended. When a move on such a row returns `GameOver`, store `FINISHED` then. Issue 10 handles the rest.
- Declare `version` as `Long?` in `GameEntity`. For a non-null primitive, Spring Data treats `0` as "new entity" and would insert instead of update.
- `assignWhitePlayer` and `assignBlackPlayer` are custom queries that bypass `@Version`: they must set `status`, `updated_at` and `version = version + 1` themselves.
- `GameService.kt` is already 180 lines. Split it instead of growing it.

## Tests
- Status after create, join, move, checkmate and a draw
- A move in a `WAITING` game is rejected
- A concurrent join and move, and two concurrent moves: no lost update
- Applying `schema.sql` twice, and to a table in the old format with rows, succeeds and backfills correctly

## Docs
arc42 chapters 3, 5 and 8, plus an ADR for status and optimistic locking.
