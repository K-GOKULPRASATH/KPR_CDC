-- Add institutional designation column to users for email-pattern role/scope resolution
-- Compatible with PostgreSQL 15+ and H2 2.x (MODE=PostgreSQL)

ALTER TABLE users
    ADD COLUMN designation VARCHAR(40) NOT NULL DEFAULT 'REGULAR_STUDENT';

ALTER TABLE users
    ADD CONSTRAINT chk_users_designation CHECK (
        designation IN (
            'REGULAR_STUDENT',
            'LATERAL_STUDENT',
            'DEPARTMENT_COORDINATOR',
            'PLACEMENT_OFFICER',
            'TECHNICAL_TRAINER',
            'DEPARTMENT_OFFICE',
            'DIRECTOR_OF_PLACEMENT',
            'PLATFORM_ADMIN'
        )
    );
