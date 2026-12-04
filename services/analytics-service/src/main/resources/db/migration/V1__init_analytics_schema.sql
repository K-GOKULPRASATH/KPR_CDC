-- Sprint 4: Initial schema for kpr_pip_analytics
-- Compatible with PostgreSQL 15+ and H2 2.x (MODE=PostgreSQL)

CREATE TABLE sync_checkpoints (
    source_name VARCHAR(30) NOT NULL,
    last_cursor_at TIMESTAMP WITH TIME ZONE,
    last_sync_started_at TIMESTAMP WITH TIME ZONE,
    last_sync_completed_at TIMESTAMP WITH TIME ZONE,
    last_sync_status VARCHAR(20) NOT NULL DEFAULT 'NEVER_RUN',
    records_synced_last_run INTEGER NOT NULL DEFAULT 0,
    total_records_synced BIGINT NOT NULL DEFAULT 0,
    last_error_message VARCHAR(500),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_sync_checkpoints PRIMARY KEY (source_name),
    CONSTRAINT chk_sync_checkpoints_source CHECK (source_name IN ('AUTH', 'APTITUDE', 'COMPILER')),
    CONSTRAINT chk_sync_checkpoints_status CHECK (last_sync_status IN ('NEVER_RUN', 'RUNNING', 'SUCCEEDED', 'PARTIAL', 'FAILED')),
    CONSTRAINT chk_sync_checkpoints_last_run CHECK (records_synced_last_run >= 0),
    CONSTRAINT chk_sync_checkpoints_total CHECK (total_records_synced >= 0)
);

CREATE TABLE synced_students (
    student_id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(255) NOT NULL,
    department VARCHAR(100) NOT NULL,
    passing_year INTEGER,
    designation VARCHAR(40) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    source_created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    source_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    synced_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_synced_students PRIMARY KEY (student_id),
    CONSTRAINT uk_synced_students_email UNIQUE (email),
    CONSTRAINT chk_synced_students_passing_year CHECK (passing_year IS NULL OR (passing_year >= 2000 AND passing_year <= 2100)),
    CONSTRAINT chk_synced_students_designation CHECK (designation IN ('REGULAR_STUDENT', 'LATERAL_STUDENT'))
);

CREATE INDEX idx_synced_students_dept_year_active ON synced_students (department, passing_year, is_active);
CREATE INDEX idx_synced_students_source_updated ON synced_students (source_updated_at);

CREATE TABLE synced_aptitude_attempts (
    attempt_id UUID NOT NULL,
    test_id UUID NOT NULL,
    test_title VARCHAR(200) NOT NULL,
    test_department VARCHAR(100) NOT NULL,
    student_id UUID NOT NULL,
    student_email VARCHAR(255) NOT NULL,
    student_department VARCHAR(100) NOT NULL,
    student_passing_year INTEGER,
    status VARCHAR(25) NOT NULL,
    raw_score NUMERIC(8, 2) NOT NULL DEFAULT 0.00,
    max_score NUMERIC(8, 2) NOT NULL DEFAULT 0.00,
    percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    passed BOOLEAN NOT NULL DEFAULT FALSE,
    strike_count INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE,
    source_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    synced_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_synced_aptitude_attempts PRIMARY KEY (attempt_id),
    CONSTRAINT chk_synced_apt_passing_year CHECK (student_passing_year IS NULL OR (student_passing_year >= 2000 AND student_passing_year <= 2100)),
    CONSTRAINT chk_synced_apt_status CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'TIMED_OUT', 'ELIMINATED')),
    CONSTRAINT chk_synced_apt_max_score CHECK (max_score >= 0),
    CONSTRAINT chk_synced_apt_pct CHECK (percentage >= 0 AND percentage <= 100),
    CONSTRAINT chk_synced_apt_strikes CHECK (strike_count >= 0)
);

CREATE INDEX idx_synced_apt_student_status ON synced_aptitude_attempts (student_id, status, submitted_at DESC);
CREATE INDEX idx_synced_apt_dept_year ON synced_aptitude_attempts (student_department, student_passing_year, status);
CREATE INDEX idx_synced_apt_test_status ON synced_aptitude_attempts (test_id, status);

CREATE TABLE synced_coding_submissions (
    submission_id UUID NOT NULL,
    problem_id UUID NOT NULL,
    problem_slug VARCHAR(120) NOT NULL,
    problem_title VARCHAR(200) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    student_id UUID NOT NULL,
    student_email VARCHAR(255) NOT NULL,
    student_department VARCHAR(100) NOT NULL,
    student_passing_year INTEGER,
    language VARCHAR(20) NOT NULL,
    verdict VARCHAR(30) NOT NULL,
    passed_cases INTEGER NOT NULL DEFAULT 0,
    total_cases INTEGER NOT NULL,
    score_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    synced_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_synced_coding_submissions PRIMARY KEY (submission_id),
    CONSTRAINT chk_synced_code_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_synced_code_passing_year CHECK (student_passing_year IS NULL OR (student_passing_year >= 2000 AND student_passing_year <= 2100)),
    CONSTRAINT chk_synced_code_language CHECK (language IN ('JAVA', 'CPP', 'PYTHON', 'JAVASCRIPT')),
    CONSTRAINT chk_synced_code_verdict CHECK (verdict IN ('ACCEPTED', 'WRONG_ANSWER', 'TIME_LIMIT_EXCEEDED', 'COMPILATION_ERROR', 'RUNTIME_ERROR')),
    CONSTRAINT chk_synced_code_passed CHECK (passed_cases >= 0),
    CONSTRAINT chk_synced_code_total CHECK (total_cases > 0),
    CONSTRAINT chk_synced_code_score CHECK (score_percentage >= 0 AND score_percentage <= 100),
    CONSTRAINT chk_synced_code_time CHECK (execution_time_ms >= 0)
);

CREATE INDEX idx_synced_code_student_prob ON synced_coding_submissions (student_id, problem_id, verdict);
CREATE INDEX idx_synced_code_student_time ON synced_coding_submissions (student_id, submitted_at DESC);
CREATE INDEX idx_synced_code_dept_year ON synced_coding_submissions (student_department, student_passing_year, verdict);

CREATE TABLE readiness_configs (
    id UUID NOT NULL,
    name VARCHAR(120) NOT NULL,
    department VARCHAR(100) NOT NULL DEFAULT 'ALL',
    target_passing_year INTEGER,
    aptitude_weight NUMERIC(5, 2) NOT NULL DEFAULT 45.00,
    coding_weight NUMERIC(5, 2) NOT NULL DEFAULT 45.00,
    consistency_weight NUMERIC(5, 2) NOT NULL DEFAULT 10.00,
    min_aptitude_tests INTEGER NOT NULL DEFAULT 2,
    min_coding_solved INTEGER NOT NULL DEFAULT 5,
    ready_threshold_score NUMERIC(5, 2) NOT NULL DEFAULT 70.00,
    developing_threshold_score NUMERIC(5, 2) NOT NULL DEFAULT 40.00,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_readiness_configs PRIMARY KEY (id),
    CONSTRAINT chk_readiness_configs_passing_year CHECK (target_passing_year IS NULL OR (target_passing_year >= 2000 AND target_passing_year <= 2100)),
    CONSTRAINT chk_readiness_configs_apt_weight CHECK (aptitude_weight >= 0 AND aptitude_weight <= 100),
    CONSTRAINT chk_readiness_configs_code_weight CHECK (coding_weight >= 0 AND coding_weight <= 100),
    CONSTRAINT chk_readiness_configs_cons_weight CHECK (consistency_weight >= 0 AND consistency_weight <= 100),
    CONSTRAINT chk_readiness_configs_weight_sum CHECK (aptitude_weight + coding_weight + consistency_weight = 100.00),
    CONSTRAINT chk_readiness_configs_min_apt CHECK (min_aptitude_tests >= 0),
    CONSTRAINT chk_readiness_configs_min_code CHECK (min_coding_solved >= 0),
    CONSTRAINT chk_readiness_configs_thresholds CHECK (developing_threshold_score >= 0 AND developing_threshold_score < ready_threshold_score AND ready_threshold_score <= 100)
);

CREATE INDEX idx_readiness_configs_scope ON readiness_configs (department, target_passing_year, is_active);

CREATE TABLE student_readiness_snapshots (
    student_id UUID NOT NULL,
    student_name VARCHAR(120) NOT NULL,
    student_email VARCHAR(255) NOT NULL,
    department VARCHAR(100) NOT NULL,
    passing_year INTEGER,
    designation VARCHAR(40) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    readiness_config_id UUID,
    aptitude_attempts_count INTEGER NOT NULL DEFAULT 0,
    aptitude_passed_count INTEGER NOT NULL DEFAULT 0,
    aptitude_avg_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    aptitude_best_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    aptitude_total_strikes INTEGER NOT NULL DEFAULT 0,
    aptitude_eliminated_count INTEGER NOT NULL DEFAULT 0,
    coding_submissions_count INTEGER NOT NULL DEFAULT 0,
    coding_accepted_submissions INTEGER NOT NULL DEFAULT 0,
    coding_problems_attempted INTEGER NOT NULL DEFAULT 0,
    coding_problems_solved INTEGER NOT NULL DEFAULT 0,
    coding_easy_solved INTEGER NOT NULL DEFAULT 0,
    coding_medium_solved INTEGER NOT NULL DEFAULT 0,
    coding_hard_solved INTEGER NOT NULL DEFAULT 0,
    coding_avg_score NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    consistency_score NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    overall_readiness_score NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    readiness_band VARCHAR(20) NOT NULL DEFAULT 'AT_RISK',
    last_activity_at TIMESTAMP WITH TIME ZONE,
    computed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_student_readiness_snapshots PRIMARY KEY (student_id),
    CONSTRAINT fk_readiness_student FOREIGN KEY (student_id) REFERENCES synced_students (student_id) ON DELETE CASCADE,
    CONSTRAINT fk_readiness_config FOREIGN KEY (readiness_config_id) REFERENCES readiness_configs (id) ON DELETE SET NULL,
    CONSTRAINT chk_readiness_passing_year CHECK (passing_year IS NULL OR (passing_year >= 2000 AND passing_year <= 2100)),
    CONSTRAINT chk_readiness_designation CHECK (designation IN ('REGULAR_STUDENT', 'LATERAL_STUDENT')),
    CONSTRAINT chk_readiness_apt_counts CHECK (aptitude_attempts_count >= 0 AND aptitude_passed_count >= 0 AND aptitude_total_strikes >= 0 AND aptitude_eliminated_count >= 0),
    CONSTRAINT chk_readiness_apt_pcts CHECK (aptitude_avg_percentage >= 0 AND aptitude_avg_percentage <= 100 AND aptitude_best_percentage >= 0 AND aptitude_best_percentage <= 100),
    CONSTRAINT chk_readiness_code_counts CHECK (coding_submissions_count >= 0 AND coding_accepted_submissions >= 0 AND coding_problems_attempted >= 0 AND coding_problems_solved >= 0 AND coding_easy_solved >= 0 AND coding_medium_solved >= 0 AND coding_hard_solved >= 0),
    CONSTRAINT chk_readiness_scores CHECK (coding_avg_score >= 0 AND coding_avg_score <= 100 AND consistency_score >= 0 AND consistency_score <= 100 AND overall_readiness_score >= 0 AND overall_readiness_score <= 100),
    CONSTRAINT chk_readiness_band CHECK (readiness_band IN ('READY', 'DEVELOPING', 'AT_RISK'))
);

CREATE INDEX idx_readiness_dept_year_band ON student_readiness_snapshots (department, passing_year, readiness_band, overall_readiness_score DESC);
CREATE INDEX idx_readiness_score ON student_readiness_snapshots (overall_readiness_score DESC);
CREATE INDEX idx_readiness_email ON student_readiness_snapshots (student_email);

CREATE TABLE cohorts (
    id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    cohort_type VARCHAR(20) NOT NULL,
    department VARCHAR(100) NOT NULL,
    target_passing_year INTEGER,
    filter_criteria JSONB NOT NULL,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_cohorts PRIMARY KEY (id),
    CONSTRAINT uk_cohorts_name UNIQUE (name),
    CONSTRAINT chk_cohorts_type CHECK (cohort_type IN ('DYNAMIC', 'CURATED')),
    CONSTRAINT chk_cohorts_passing_year CHECK (target_passing_year IS NULL OR (target_passing_year >= 2000 AND target_passing_year <= 2100))
);

CREATE INDEX idx_cohorts_dept_year_archived ON cohorts (department, target_passing_year, is_archived);
CREATE INDEX idx_cohorts_type ON cohorts (cohort_type, is_archived);

CREATE TABLE cohort_members (
    id UUID NOT NULL,
    cohort_id UUID NOT NULL,
    student_id UUID NOT NULL,
    added_by UUID NOT NULL,
    notes VARCHAR(300),
    added_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_cohort_members PRIMARY KEY (id),
    CONSTRAINT uk_cohort_members_cohort_student UNIQUE (cohort_id, student_id),
    CONSTRAINT fk_cohort_members_cohort FOREIGN KEY (cohort_id) REFERENCES cohorts (id) ON DELETE CASCADE,
    CONSTRAINT fk_cohort_members_student FOREIGN KEY (student_id) REFERENCES synced_students (student_id) ON DELETE CASCADE
);

CREATE INDEX idx_cohort_members_student ON cohort_members (student_id);

CREATE TABLE placement_drives (
    id UUID NOT NULL,
    company_name VARCHAR(150) NOT NULL,
    role_title VARCHAR(150) NOT NULL,
    description TEXT,
    drive_date TIMESTAMP WITH TIME ZONE,
    eligible_departments JSONB NOT NULL,
    target_passing_year INTEGER NOT NULL,
    min_readiness_score NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    min_aptitude_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    min_coding_solved INTEGER NOT NULL DEFAULT 0,
    max_proctoring_strikes INTEGER NOT NULL DEFAULT 3,
    exclude_eliminated BOOLEAN NOT NULL DEFAULT TRUE,
    cohort_id UUID,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_placement_drives PRIMARY KEY (id),
    CONSTRAINT fk_placement_drives_cohort FOREIGN KEY (cohort_id) REFERENCES cohorts (id) ON DELETE SET NULL,
    CONSTRAINT chk_placement_drives_passing_year CHECK (target_passing_year >= 2000 AND target_passing_year <= 2100),
    CONSTRAINT chk_placement_drives_min_readiness CHECK (min_readiness_score >= 0 AND min_readiness_score <= 100),
    CONSTRAINT chk_placement_drives_min_apt CHECK (min_aptitude_percentage >= 0 AND min_aptitude_percentage <= 100),
    CONSTRAINT chk_placement_drives_min_code CHECK (min_coding_solved >= 0),
    CONSTRAINT chk_placement_drives_max_strikes CHECK (max_proctoring_strikes >= 0),
    CONSTRAINT chk_placement_drives_status CHECK (status IN ('DRAFT', 'OPEN', 'SHORTLISTING', 'CLOSED', 'ARCHIVED'))
);

CREATE INDEX idx_placement_drives_status_year ON placement_drives (status, target_passing_year);
CREATE INDEX idx_placement_drives_created_by ON placement_drives (created_by);

CREATE TABLE drive_shortlists (
    id UUID NOT NULL,
    drive_id UUID NOT NULL,
    student_id UUID NOT NULL,
    eligibility_matched BOOLEAN NOT NULL DEFAULT TRUE,
    stage VARCHAR(30) NOT NULL DEFAULT 'ELIGIBLE',
    readiness_score_at_eval NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    aptitude_avg_at_eval NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    coding_solved_at_eval INTEGER NOT NULL DEFAULT 0,
    reviewer_notes VARCHAR(500),
    updated_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_drive_shortlists PRIMARY KEY (id),
    CONSTRAINT uk_drive_shortlists_drive_student UNIQUE (drive_id, student_id),
    CONSTRAINT fk_drive_shortlists_drive FOREIGN KEY (drive_id) REFERENCES placement_drives (id) ON DELETE CASCADE,
    CONSTRAINT fk_drive_shortlists_student FOREIGN KEY (student_id) REFERENCES synced_students (student_id) ON DELETE CASCADE,
    CONSTRAINT chk_drive_shortlists_stage CHECK (stage IN ('ELIGIBLE', 'SHORTLISTED', 'INTERVIEWING', 'SELECTED', 'REJECTED', 'WITHDRAWN')),
    CONSTRAINT chk_drive_shortlists_readiness CHECK (readiness_score_at_eval >= 0 AND readiness_score_at_eval <= 100),
    CONSTRAINT chk_drive_shortlists_apt CHECK (aptitude_avg_at_eval >= 0 AND aptitude_avg_at_eval <= 100),
    CONSTRAINT chk_drive_shortlists_code CHECK (coding_solved_at_eval >= 0)
);

CREATE INDEX idx_drive_shortlists_drive_stage ON drive_shortlists (drive_id, stage);
CREATE INDEX idx_drive_shortlists_student ON drive_shortlists (student_id);

CREATE TABLE analytics_audit_logs (
    id UUID NOT NULL,
    actor_id UUID NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    actor_designation VARCHAR(40) NOT NULL,
    action VARCHAR(60) NOT NULL,
    resource_type VARCHAR(40) NOT NULL,
    resource_id VARCHAR(120),
    metadata JSONB NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_analytics_audit_logs PRIMARY KEY (id),
    CONSTRAINT chk_audit_logs_action CHECK (action IN (
        'SYNC_TRIGGERED',
        'READINESS_CONFIG_UPDATED',
        'COHORT_CREATED',
        'COHORT_UPDATED',
        'COHORT_MEMBERS_UPDATED',
        'DRIVE_CREATED',
        'DRIVE_UPDATED',
        'DRIVE_SHORTLIST_GENERATED',
        'DRIVE_SHORTLIST_STAGE_UPDATED',
        'CSV_EXPORTED'
    )),
    CONSTRAINT chk_audit_logs_resource CHECK (resource_type IN ('SYNC', 'READINESS_CONFIG', 'COHORT', 'PLACEMENT_DRIVE', 'EXPORT'))
);

CREATE INDEX idx_audit_logs_occurred ON analytics_audit_logs (occurred_at DESC);
CREATE INDEX idx_audit_logs_actor ON analytics_audit_logs (actor_id, occurred_at DESC);
CREATE INDEX idx_audit_logs_action ON analytics_audit_logs (action, occurred_at DESC);

-- Seed initial sync checkpoints and global default readiness configuration
INSERT INTO sync_checkpoints (source_name, last_sync_status, records_synced_last_run, total_records_synced, updated_at)
VALUES
    ('AUTH', 'NEVER_RUN', 0, 0, CURRENT_TIMESTAMP),
    ('APTITUDE', 'NEVER_RUN', 0, 0, CURRENT_TIMESTAMP),
    ('COMPILER', 'NEVER_RUN', 0, 0, CURRENT_TIMESTAMP);

INSERT INTO readiness_configs (
    id, name, department, target_passing_year,
    aptitude_weight, coding_weight, consistency_weight,
    min_aptitude_tests, min_coding_solved,
    ready_threshold_score, developing_threshold_score,
    is_active, created_by, created_at, updated_at
) VALUES (
    '00000000-0000-0000-0000-000000000001',
    'Default Placement Readiness',
    'ALL',
    NULL,
    45.00, 45.00, 10.00,
    2, 5,
    70.00, 40.00,
    TRUE,
    '00000000-0000-0000-0000-000000000000',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);
