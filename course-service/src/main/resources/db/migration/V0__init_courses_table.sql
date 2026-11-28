-- V0: Base courses table for fresh databases (idempotent on existing databases)
CREATE TABLE IF NOT EXISTS courses (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255),
    instructor VARCHAR(255),
    instructor_id VARCHAR(255),
    capacity INTEGER NOT NULL DEFAULT 0,
    enrolled_count INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(255) NOT NULL DEFAULT 'OPEN',
    enrollment_deadline TIMESTAMP,
    category VARCHAR(255)
);
