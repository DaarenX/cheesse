CREATE TABLE IF NOT EXISTS games (
    id BIGSERIAL PRIMARY KEY,
    fen VARCHAR(255) NOT NULL DEFAULT 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1',
    pgn TEXT NOT NULL DEFAULT '',
    join_token UUID NOT NULL UNIQUE,
    white_player_id BIGINT,
    white_player_token UUID,
    black_player_id BIGINT,
    black_player_token UUID
);

-- Move history (start position + space-separated UCI moves), needed for threefold repetition.
-- Games created before these columns existed start their history at their current position.
ALTER TABLE games ADD COLUMN IF NOT EXISTS start_fen VARCHAR(255);
UPDATE games SET start_fen = fen WHERE start_fen IS NULL;
ALTER TABLE games ALTER COLUMN start_fen SET DEFAULT 'rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1';
ALTER TABLE games ALTER COLUMN start_fen SET NOT NULL;
ALTER TABLE games ADD COLUMN IF NOT EXISTS move_history TEXT NOT NULL DEFAULT '';

-- Status and result (ADR-009). Legacy games that already ended cannot be detected here: they become ACTIVE
-- and are finished by the next move.
ALTER TABLE games ADD COLUMN IF NOT EXISTS status VARCHAR(16);
UPDATE games
SET status = CASE WHEN white_player_id IS NOT NULL AND black_player_id IS NOT NULL THEN 'ACTIVE' ELSE 'WAITING' END
WHERE status IS NULL;
ALTER TABLE games ALTER COLUMN status SET DEFAULT 'WAITING';
ALTER TABLE games ALTER COLUMN status SET NOT NULL;
ALTER TABLE games ADD COLUMN IF NOT EXISTS winner VARCHAR(8);
ALTER TABLE games ADD COLUMN IF NOT EXISTS end_reason VARCHAR(32);

ALTER TABLE games ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
UPDATE games SET created_at = now() WHERE created_at IS NULL;
ALTER TABLE games ALTER COLUMN created_at SET DEFAULT now();
ALTER TABLE games ALTER COLUMN created_at SET NOT NULL;
ALTER TABLE games ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;
UPDATE games SET updated_at = now() WHERE updated_at IS NULL;
ALTER TABLE games ALTER COLUMN updated_at SET DEFAULT now();
ALTER TABLE games ALTER COLUMN updated_at SET NOT NULL;

-- Optimistic locking
ALTER TABLE games ADD COLUMN IF NOT EXISTS version BIGINT;
UPDATE games SET version = 0 WHERE version IS NULL;
ALTER TABLE games ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE games ALTER COLUMN version SET NOT NULL;

-- Clocks of timed games. All of them are NULL if the time is unlimited, and turn_started_at while no clock is running.
ALTER TABLE games ADD COLUMN IF NOT EXISTS time_initial_ms BIGINT;
ALTER TABLE games ADD COLUMN IF NOT EXISTS time_increment_ms BIGINT;
ALTER TABLE games ADD COLUMN IF NOT EXISTS white_remaining_ms BIGINT;
ALTER TABLE games ADD COLUMN IF NOT EXISTS black_remaining_ms BIGINT;
ALTER TABLE games ADD COLUMN IF NOT EXISTS turn_started_at TIMESTAMPTZ;
