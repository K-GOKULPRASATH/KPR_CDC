-- Add passing_year column to users for cohort grouping (Regular: admission+4, Lateral: admission+3)
-- Compatible with PostgreSQL 15+ and H2 2.x (MODE=PostgreSQL)

ALTER TABLE users
    ADD COLUMN passing_year INTEGER;

ALTER TABLE users
    ADD CONSTRAINT chk_users_passing_year CHECK (
        passing_year IS NULL OR (passing_year >= 2000 AND passing_year <= 2100)
    );

CREATE INDEX idx_users_department_passing_year ON users (department, passing_year);
