ALTER TABLE films
ADD COLUMN runtime_minutes INTEGER
CHECK (
    runtime_minutes IS NULL
        OR (typeof(runtime_minutes) = 'integer' AND runtime_minutes > 0)
    );