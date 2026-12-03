export type ProgrammingLanguage = "JAVA" | "CPP" | "PYTHON" | "JAVASCRIPT";

export type ProblemDifficulty = "EASY" | "MEDIUM" | "HARD";

export type ProblemStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";

export type SubmissionVerdict =
  | "ACCEPTED"
  | "WRONG_ANSWER"
  | "TIME_LIMIT_EXCEEDED"
  | "COMPILATION_ERROR"
  | "RUNTIME_ERROR";

export interface CompilerPagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface UpsertTestCaseRequest {
  displayOrder: number;
  stdinInput: string;
  expectedOutput: string;
  isSample: boolean;
  explanation?: string | null;
  weight?: number;
}

export interface CreateCodingProblemRequest {
  title: string;
  slug?: string | null;
  statement: string;
  difficulty: ProblemDifficulty;
  department: string;
  targetPassingYear?: number | null;
  allowedLanguages: ProgrammingLanguage[];
  starterCode?: Partial<Record<ProgrammingLanguage, string>>;
  timeLimitMs?: number;
  memoryLimitMb?: number;
  testCases: UpsertTestCaseRequest[];
}

export type UpdateCodingProblemRequest = CreateCodingProblemRequest;

export interface AdminTestCaseResponse {
  id: string;
  displayOrder: number;
  stdinInput: string;
  expectedOutput: string;
  isSample: boolean;
  explanation: string | null;
  weight: number;
  createdAt: string;
  updatedAt: string;
}

export interface AdminCodingProblemSummaryResponse {
  id: string;
  slug: string;
  title: string;
  difficulty: ProblemDifficulty;
  department: string;
  targetPassingYear: number | null;
  allowedLanguages: ProgrammingLanguage[];
  status: ProblemStatus;
  active: boolean;
  sampleCaseCount: number;
  hiddenCaseCount: number;
  submissionCount: number;
  acceptedCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface AdminCodingProblemDetailResponse {
  id: string;
  slug: string;
  title: string;
  statement: string;
  difficulty: ProblemDifficulty;
  department: string;
  targetPassingYear: number | null;
  allowedLanguages: ProgrammingLanguage[];
  starterCode: Partial<Record<ProgrammingLanguage, string>>;
  timeLimitMs: number;
  memoryLimitMb: number;
  status: ProblemStatus;
  active: boolean;
  testCases: AdminTestCaseResponse[];
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface AdminSubmissionSummaryResponse {
  id: string;
  studentId: string;
  studentEmail: string;
  studentDepartment: string;
  studentPassingYear: number | null;
  studentDesignation: string;
  language: ProgrammingLanguage;
  verdict: SubmissionVerdict;
  passedCases: number;
  totalCases: number;
  scorePercentage: number;
  executionTimeMs: number;
  submittedAt: string;
}

export interface AdminSubmissionCaseResultDto {
  caseOrder: number;
  isSample: boolean;
  passed: boolean;
  caseVerdict: SubmissionVerdict;
  executionTimeMs: number;
  input: string | null;
  expectedOutput: string | null;
  actualStdout: string | null;
  stderr: string | null;
}

export interface AdminSubmissionDetailResponse {
  id: string;
  problemId: string;
  problemTitle: string;
  studentId: string;
  studentEmail: string;
  studentDepartment: string;
  studentPassingYear: number | null;
  studentDesignation: string;
  language: ProgrammingLanguage;
  sourceCode: string;
  verdict: SubmissionVerdict;
  passedCases: number;
  totalCases: number;
  scorePercentage: number;
  executionTimeMs: number;
  compilerStderr: string | null;
  submittedAt: string;
  caseResults: AdminSubmissionCaseResultDto[];
}

export interface StudentSampleTestCaseDto {
  id: string;
  displayOrder: number;
  stdinInput: string;
  expectedOutput: string;
  explanation: string | null;
}

export interface StudentCodingProblemSummaryResponse {
  id: string;
  slug: string;
  title: string;
  difficulty: ProblemDifficulty;
  department: string;
  targetPassingYear: number | null;
  allowedLanguages: ProgrammingLanguage[];
  timeLimitMs: number;
  memoryLimitMb: number;
  updatedAt: string;
}

export interface StudentCodingProblemDetailResponse {
  id: string;
  slug: string;
  title: string;
  statement: string;
  difficulty: ProblemDifficulty;
  department: string;
  targetPassingYear: number | null;
  allowedLanguages: ProgrammingLanguage[];
  starterCode: Partial<Record<ProgrammingLanguage, string>>;
  timeLimitMs: number;
  memoryLimitMb: number;
  sampleTestCases: StudentSampleTestCaseDto[];
  updatedAt: string;
}

export interface RunCodeRequest {
  language: ProgrammingLanguage;
  sourceCode: string;
  customStdin?: string | null;
}

export interface RunCodeResponse {
  language: ProgrammingLanguage;
  verdict: SubmissionVerdict;
  stdout: string;
  stderr: string;
  executionTimeMs: number;
  timedOut: boolean;
  compiled: boolean;
}

export interface SubmitCodeRequest {
  language: ProgrammingLanguage;
  sourceCode: string;
}

export interface StudentSubmissionCaseResultDto {
  id: string;
  caseOrder: number;
  sample: boolean;
  passed: boolean;
  caseVerdict: SubmissionVerdict;
  executionTimeMs: number;
  stdinInput: string | null;
  expectedOutput: string | null;
  actualStdout: string | null;
  stderr: string | null;
}

export interface StudentSubmissionSummaryResponse {
  id: string;
  problemId: string;
  problemSlug: string;
  problemTitle: string;
  language: ProgrammingLanguage;
  verdict: SubmissionVerdict;
  passedCases: number;
  totalCases: number;
  scorePercentage: number;
  executionTimeMs: number;
  submittedAt: string;
}

export interface StudentSubmissionDetailResponse {
  id: string;
  problemId: string;
  problemSlug: string;
  problemTitle: string;
  language: ProgrammingLanguage;
  sourceCode: string;
  verdict: SubmissionVerdict;
  passedCases: number;
  totalCases: number;
  scorePercentage: number;
  executionTimeMs: number;
  compilerStderr: string | null;
  submittedAt: string;
  caseResults: StudentSubmissionCaseResultDto[];
}
