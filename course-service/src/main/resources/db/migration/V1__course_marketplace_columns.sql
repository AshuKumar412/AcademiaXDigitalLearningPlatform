-- V1: Non-destructive marketplace columns & legacy active course visibility preservation
ALTER TABLE courses ADD COLUMN IF NOT EXISTS price NUMERIC(10, 2) NOT NULL DEFAULT 0;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS description TEXT;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS thumbnail VARCHAR(512);
ALTER TABLE courses ADD COLUMN IF NOT EXISTS approval_status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED';
ALTER TABLE courses ADD COLUMN IF NOT EXISTS rejection_reason TEXT;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS featured_flag BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS syllabus TEXT;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS duration VARCHAR(120);

-- Ensure any legacy courses without approval_status remain PUBLISHED and visible
UPDATE courses SET approval_status = 'PUBLISHED' WHERE approval_status IS NULL OR approval_status = '';
