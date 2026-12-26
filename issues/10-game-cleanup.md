# 10: Delete abandoned lobbies and games

**Type**: feature · **Module**: `server` · **Depends on**: 02

## Context
Rows in `games` are never deleted (arc42 risk R-03). The original TODO suggested Redis for lobbies. **Decision**: stay with PostgreSQL and a scheduled job, so self-hosters need no extra service.

## Requirements
- [x] A scheduled job (default: hourly) deletes
  - `WAITING` games created more than 24 h ago
  - `ACTIVE` games not updated for more than 24 h
- [x] `FINISHED` games are kept permanently
- [x] Games with a connected player are never deleted
- [x] Both ages and the interval are configurable under `cheesse.cleanup.*`
- [x] Before deleting an `ACTIVE` game, replay its history. If it is actually over (possible for games from before issue 02), store `FINISHED` and its outcome instead of deleting it.
- [x] Log the number of deleted games per run at info level, and nothing when it is zero

## Implementation notes
- Use `@Scheduled` with `@EnableScheduling` and a non-blocking implementation.
- Repeat status and age in the `DELETE` condition, so that a join or move between check and deletion wins.
- The set of connected games comes from the connection registry (in `GameSessionWebSocketHandler`, or its own class after issue 03).

## Tests
Call the job directly instead of waiting for the schedule: old and new lobbies, old and new active games, an old finished game, an old lobby with a connected host, and a legacy `ACTIVE` row that ended in checkmate.

## Docs
arc42 chapters 7 (configuration), 8 and 11 (mark R-03 resolved).
