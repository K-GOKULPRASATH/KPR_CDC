-- Sprint 2: Initial schema for kpr_pip_aptitude
-- Compatible with PostgreSQL 15+ and H2 2.x (MODE=PostgreSQL)

CREATE TABLE questions (
    id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    prompt TEXT NOT NULL,
    category VARCHAR(40) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    options_json JSONB NOT NULL,
    correct_option_index INTEGER NOT NULL,
    explanation TEXT,
    marks INTEGER NOT NULL DEFAULT 1,
    negative_marks NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_questions PRIMARY KEY (id),
    CONSTRAINT chk_questions_category CHECK (category IN ('QUANTITATIVE', 'LOGICAL', 'VERBAL', 'TECHNICAL_MCQ')),
    CONSTRAINT chk_questions_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_questions_correct_index CHECK (correct_option_index >= 0),
    CONSTRAINT chk_questions_marks CHECK (marks > 0),
    CONSTRAINT chk_questions_negative_marks CHECK (negative_marks >= 0)
);

CREATE INDEX idx_questions_category_difficulty ON questions (category, difficulty, is_active);
CREATE INDEX idx_questions_created_by ON questions (created_by);

CREATE TABLE tests (
    id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    department VARCHAR(100) NOT NULL,
    target_passing_year INTEGER,
    assignment_mode VARCHAR(20) NOT NULL DEFAULT 'DEPARTMENT',
    duration_minutes INTEGER NOT NULL,
    grace_window_seconds INTEGER NOT NULL DEFAULT 30,
    max_strikes INTEGER NOT NULL DEFAULT 3,
    pass_percentage NUMERIC(5, 2) NOT NULL DEFAULT 50.00,
    shuffle_questions BOOLEAN NOT NULL DEFAULT FALSE,
    proctoring_required BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    starts_at TIMESTAMP WITH TIME ZONE,
    ends_at TIMESTAMP WITH TIME ZONE,
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_tests PRIMARY KEY (id),
    CONSTRAINT chk_tests_assignment_mode CHECK (assignment_mode IN ('DEPARTMENT', 'ASSIGNED_ONLY')),
    CONSTRAINT chk_tests_duration CHECK (duration_minutes >= 1 AND duration_minutes <= 240),
    CONSTRAINT chk_tests_grace CHECK (grace_window_seconds >= 0 AND grace_window_seconds <= 300),
    CONSTRAINT chk_tests_max_strikes CHECK (max_strikes >= 1 AND max_strikes <= 10),
    CONSTRAINT chk_tests_pass_percentage CHECK (pass_percentage >= 0 AND pass_percentage <= 100),
    CONSTRAINT chk_tests_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    CONSTRAINT chk_tests_passing_year CHECK (target_passing_year IS NULL OR (target_passing_year >= 2000 AND target_passing_year <= 2100)),
    CONSTRAINT chk_tests_window CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)
);

CREATE INDEX idx_tests_status_department ON tests (status, department);
CREATE INDEX idx_tests_window ON tests (starts_at, ends_at);
CREATE INDEX idx_tests_created_by ON tests (created_by);

CREATE TABLE test_questions (
    test_id UUID NOT NULL,
    question_id UUID NOT NULL,
    display_order INTEGER NOT NULL,
    marks_override INTEGER,
    CONSTRAINT pk_test_questions PRIMARY KEY (test_id, question_id),
    CONSTRAINT uk_test_questions_order UNIQUE (test_id, display_order),
    CONSTRAINT fk_test_questions_test FOREIGN KEY (test_id) REFERENCES tests (id) ON DELETE CASCADE,
    CONSTRAINT fk_test_questions_question FOREIGN KEY (question_id) REFERENCES questions (id) ON DELETE RESTRICT,
    CONSTRAINT chk_test_questions_order CHECK (display_order >= 0),
    CONSTRAINT chk_test_questions_marks_override CHECK (marks_override IS NULL OR marks_override > 0)
);

CREATE INDEX idx_test_questions_question_id ON test_questions (question_id);

CREATE TABLE test_assignments (
    id UUID NOT NULL,
    test_id UUID NOT NULL,
    student_email VARCHAR(255) NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_test_assignments PRIMARY KEY (id),
    CONSTRAINT uk_test_assignments_test_email UNIQUE (test_id, student_email),
    CONSTRAINT fk_test_assignments_test FOREIGN KEY (test_id) REFERENCES tests (id) ON DELETE CASCADE
);

CREATE INDEX idx_test_assignments_email ON test_assignments (student_email);

CREATE TABLE test_attempts (
    id UUID NOT NULL,
    test_id UUID NOT NULL,
    student_id UUID NOT NULL,
    student_email VARCHAR(255) NOT NULL,
    student_department VARCHAR(100) NOT NULL,
    student_passing_year INTEGER,
    student_designation VARCHAR(40) NOT NULL,
    status VARCHAR(25) NOT NULL,
    consent_accepted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    system_check_passed BOOLEAN NOT NULL DEFAULT FALSE,
    room_scan_passed BOOLEAN NOT NULL DEFAULT FALSE,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE,
    strike_count INTEGER NOT NULL DEFAULT 0,
    raw_score NUMERIC(8, 2) NOT NULL DEFAULT 0.00,
    max_score NUMERIC(8, 2) NOT NULL DEFAULT 0.00,
    percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    passed BOOLEAN NOT NULL DEFAULT FALSE,
    correct_count INTEGER NOT NULL DEFAULT 0,
    wrong_count INTEGER NOT NULL DEFAULT 0,
    unanswered_count INTEGER NOT NULL DEFAULT 0,
    proctoring_summary JSONB NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_test_attempts PRIMARY KEY (id),
    CONSTRAINT uk_test_attempts_test_student UNIQUE (test_id, student_id),
    CONSTRAINT fk_test_attempts_test FOREIGN KEY (test_id) REFERENCES tests (id) ON DELETE RESTRICT,
    CONSTRAINT chk_test_attempts_status CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'TIMED_OUT', 'ELIMINATED')),
    CONSTRAINT chk_test_attempts_strikes CHECK (strike_count >= 0)
);

CREATE INDEX idx_test_attempts_student_started ON test_attempts (student_id, started_at DESC);
CREATE INDEX idx_test_attempts_test_status ON test_attempts (test_id, status);

CREATE TABLE attempt_answers (
    id UUID NOT NULL,
    attempt_id UUID NOT NULL,
    question_id UUID NOT NULL,
    selected_option_index INTEGER,
    is_correct BOOLEAN,
    marks_awarded NUMERIC(6, 2),
    answered_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_attempt_answers PRIMARY KEY (id),
    CONSTRAINT uk_attempt_answers_attempt_question UNIQUE (attempt_id, question_id),
    CONSTRAINT fk_attempt_answers_attempt FOREIGN KEY (attempt_id) REFERENCES test_attempts (id) ON DELETE CASCADE,
    CONSTRAINT fk_attempt_answers_question FOREIGN KEY (question_id) REFERENCES questions (id) ON DELETE RESTRICT,
    CONSTRAINT chk_attempt_answers_selected CHECK (selected_option_index IS NULL OR selected_option_index >= 0)
);

CREATE INDEX idx_attempt_answers_attempt_id ON attempt_answers (attempt_id);

CREATE TABLE proctoring_events (
    id UUID NOT NULL,
    attempt_id UUID NOT NULL,
    client_event_id UUID NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    strike_number INTEGER,
    detail VARCHAR(500) NOT NULL,
    metadata JSONB NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_proctoring_events PRIMARY KEY (id),
    CONSTRAINT uk_proctoring_events_attempt_client_event UNIQUE (attempt_id, client_event_id),
    CONSTRAINT fk_proctoring_events_attempt FOREIGN KEY (attempt_id) REFERENCES test_attempts (id) ON DELETE CASCADE,
    CONSTRAINT chk_proctoring_events_type CHECK (
        event_type IN (
            'FACE_ABSENT',
            'MULTIPLE_PEOPLE',
            'MOBILE_PHONE_DETECTED',
            'HEAD_MOVEMENT',
            'NOISE_DETECTED',
            'VISIBILITY_CHANGE',
            'FULLSCREEN_EXIT',
            'KEYBOARD_DETECTED',
            'DEVICE_SHAKE',
            'SCREEN_SHARE_ENDED',
            'SYSTEM_EVENT'
        )
    ),
    CONSTRAINT chk_proctoring_events_severity CHECK (severity IN ('INFO', 'WARNING', 'STRIKE'))
);

CREATE INDEX idx_proctoring_events_attempt_occurred ON proctoring_events (attempt_id, occurred_at ASC);
CREATE INDEX idx_proctoring_events_attempt_severity ON proctoring_events (attempt_id, severity);
