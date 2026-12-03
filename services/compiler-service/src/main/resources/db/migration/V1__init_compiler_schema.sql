-- Sprint 3: Initial schema for kpr_pip_compiler
-- Compatible with PostgreSQL 15+ and H2 2.x (MODE=PostgreSQL)

CREATE TABLE coding_problems (
    id UUID NOT NULL,
    slug VARCHAR(120) NOT NULL,
    title VARCHAR(200) NOT NULL,
    statement TEXT NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    department VARCHAR(100) NOT NULL,
    target_passing_year INTEGER,
    allowed_languages JSONB NOT NULL,
    starter_code_json JSONB NOT NULL,
    time_limit_ms INTEGER NOT NULL DEFAULT 3000,
    memory_limit_mb INTEGER NOT NULL DEFAULT 256,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_coding_problems PRIMARY KEY (id),
    CONSTRAINT uk_coding_problems_slug UNIQUE (slug),
    CONSTRAINT chk_coding_problems_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT chk_coding_problems_passing_year CHECK (target_passing_year IS NULL OR (target_passing_year >= 2000 AND target_passing_year <= 2100)),
    CONSTRAINT chk_coding_problems_time_limit CHECK (time_limit_ms >= 500 AND time_limit_ms <= 5000),
    CONSTRAINT chk_coding_problems_memory_limit CHECK (memory_limit_mb >= 64 AND memory_limit_mb <= 512),
    CONSTRAINT chk_coding_problems_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

CREATE INDEX idx_coding_problems_status_dept ON coding_problems (status, department, target_passing_year, is_active);
CREATE INDEX idx_coding_problems_difficulty ON coding_problems (difficulty, status, is_active);
CREATE INDEX idx_coding_problems_created_by ON coding_problems (created_by);

CREATE TABLE coding_test_cases (
    id UUID NOT NULL,
    problem_id UUID NOT NULL,
    display_order INTEGER NOT NULL,
    stdin_input TEXT NOT NULL,
    expected_output TEXT NOT NULL,
    is_sample BOOLEAN NOT NULL DEFAULT FALSE,
    explanation VARCHAR(500),
    weight INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_coding_test_cases PRIMARY KEY (id),
    CONSTRAINT uk_coding_test_cases_problem_order UNIQUE (problem_id, display_order),
    CONSTRAINT fk_coding_test_cases_problem FOREIGN KEY (problem_id) REFERENCES coding_problems (id) ON DELETE CASCADE,
    CONSTRAINT chk_coding_test_cases_order CHECK (display_order >= 0),
    CONSTRAINT chk_coding_test_cases_weight CHECK (weight > 0)
);

CREATE INDEX idx_coding_test_cases_problem_sample ON coding_test_cases (problem_id, is_sample, display_order);

CREATE TABLE coding_submissions (
    id UUID NOT NULL,
    problem_id UUID NOT NULL,
    student_id UUID NOT NULL,
    student_email VARCHAR(255) NOT NULL,
    student_department VARCHAR(100) NOT NULL,
    student_passing_year INTEGER,
    student_designation VARCHAR(40) NOT NULL,
    language VARCHAR(20) NOT NULL,
    source_code TEXT NOT NULL,
    verdict VARCHAR(30) NOT NULL,
    passed_cases INTEGER NOT NULL DEFAULT 0,
    total_cases INTEGER NOT NULL,
    score_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    compiler_stderr TEXT,
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_coding_submissions PRIMARY KEY (id),
    CONSTRAINT fk_coding_submissions_problem FOREIGN KEY (problem_id) REFERENCES coding_problems (id) ON DELETE RESTRICT,
    CONSTRAINT chk_coding_submissions_language CHECK (language IN ('JAVA', 'CPP', 'PYTHON', 'JAVASCRIPT')),
    CONSTRAINT chk_coding_submissions_verdict CHECK (verdict IN ('ACCEPTED', 'WRONG_ANSWER', 'TIME_LIMIT_EXCEEDED', 'COMPILATION_ERROR', 'RUNTIME_ERROR')),
    CONSTRAINT chk_coding_submissions_passed CHECK (passed_cases >= 0),
    CONSTRAINT chk_coding_submissions_total CHECK (total_cases > 0),
    CONSTRAINT chk_coding_submissions_score CHECK (score_percentage >= 0 AND score_percentage <= 100),
    CONSTRAINT chk_coding_submissions_time CHECK (execution_time_ms >= 0)
);

CREATE INDEX idx_coding_submissions_student_time ON coding_submissions (student_id, submitted_at DESC);
CREATE INDEX idx_coding_submissions_problem_student ON coding_submissions (problem_id, student_id, submitted_at DESC);
CREATE INDEX idx_coding_submissions_problem_verdict ON coding_submissions (problem_id, verdict);

CREATE TABLE submission_case_results (
    id UUID NOT NULL,
    submission_id UUID NOT NULL,
    test_case_id UUID,
    case_order INTEGER NOT NULL,
    is_sample BOOLEAN NOT NULL,
    passed BOOLEAN NOT NULL,
    case_verdict VARCHAR(30) NOT NULL,
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    actual_stdout TEXT,
    stderr TEXT,
    CONSTRAINT pk_submission_case_results PRIMARY KEY (id),
    CONSTRAINT uk_submission_case_results_sub_order UNIQUE (submission_id, case_order),
    CONSTRAINT fk_submission_case_results_sub FOREIGN KEY (submission_id) REFERENCES coding_submissions (id) ON DELETE CASCADE,
    CONSTRAINT fk_submission_case_results_case FOREIGN KEY (test_case_id) REFERENCES coding_test_cases (id) ON DELETE SET NULL,
    CONSTRAINT chk_submission_case_results_order CHECK (case_order >= 0),
    CONSTRAINT chk_submission_case_results_verdict CHECK (case_verdict IN ('ACCEPTED', 'WRONG_ANSWER', 'TIME_LIMIT_EXCEEDED', 'COMPILATION_ERROR', 'RUNTIME_ERROR')),
    CONSTRAINT chk_submission_case_results_time CHECK (execution_time_ms >= 0)
);

CREATE INDEX idx_submission_case_results_submission ON submission_case_results (submission_id, case_order ASC);
