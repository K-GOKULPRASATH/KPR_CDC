export type QuestionCategory =
  | "QUANTITATIVE"
  | "LOGICAL"
  | "VERBAL"
  | "TECHNICAL_MCQ";

export type Difficulty = "EASY" | "MEDIUM" | "HARD";

export type AssignmentMode = "DEPARTMENT" | "ASSIGNED_ONLY";

export type TestStatus = "DRAFT" | "PUBLISHED" | "ARCHIVED";

export type AttemptStatus =
  | "IN_PROGRESS"
  | "SUBMITTED"
  | "TIMED_OUT"
  | "ELIMINATED";

export type ProctoringEventType =
  | "FACE_ABSENT"
  | "MULTIPLE_PEOPLE"
  | "MOBILE_PHONE_DETECTED"
  | "HEAD_MOVEMENT"
  | "NOISE_DETECTED"
  | "VISIBILITY_CHANGE"
  | "FULLSCREEN_EXIT"
  | "KEYBOARD_DETECTED"
  | "DEVICE_SHAKE"
  | "SCREEN_SHARE_ENDED"
  | "SYSTEM_EVENT";

export type ProctoringSeverity = "INFO" | "WARNING" | "STRIKE";

export interface QuestionOption {
  index: number;
  text: string;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminQuestionResponse {
  id: string;
  title: string;
  prompt: string;
  category: QuestionCategory;
  difficulty: Difficulty;
  options: QuestionOption[];
  correctOptionIndex: number;
  explanation: string | null;
  marks: number;
  negativeMarks: number;
  active: boolean;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateQuestionRequest {
  title: string;
  prompt: string;
  category: QuestionCategory;
  difficulty: Difficulty;
  options: QuestionOption[];
  correctOptionIndex: number;
  explanation?: string;
  marks: number;
  negativeMarks: number;
}

export interface BulkImportResponse {
  importedCount: number;
  questionIds: string[];
}

export interface TestQuestionItemRequest {
  questionId: string;
  displayOrder: number;
  marksOverride?: number | null;
}

export interface CreateTestRequest {
  title: string;
  description?: string;
  department: string;
  targetPassingYear?: number | null;
  assignmentMode: AssignmentMode;
  durationMinutes: number;
  graceWindowSeconds?: number;
  maxStrikes: number;
  passPercentage: number;
  shuffleQuestions: boolean;
  proctoringRequired: boolean;
  startsAt?: string | null;
  endsAt?: string | null;
  questions: TestQuestionItemRequest[];
}

export interface AdminTestQuestionResponse {
  questionId: string;
  displayOrder: number;
  marksOverride: number | null;
  question: AdminQuestionResponse;
}

export interface AdminTestSummaryResponse {
  id: string;
  title: string;
  description: string | null;
  department: string;
  targetPassingYear: number | null;
  assignmentMode: AssignmentMode;
  durationMinutes: number;
  maxStrikes: number;
  passPercentage: number;
  proctoringRequired: boolean;
  status: TestStatus;
  startsAt: string | null;
  endsAt: string | null;
  questionCount: number;
  assignedCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface AdminTestDetailResponse {
  id: string;
  title: string;
  description: string | null;
  department: string;
  targetPassingYear: number | null;
  assignmentMode: AssignmentMode;
  durationMinutes: number;
  graceWindowSeconds: number;
  maxStrikes: number;
  passPercentage: number;
  shuffleQuestions: boolean;
  proctoringRequired: boolean;
  status: TestStatus;
  startsAt: string | null;
  endsAt: string | null;
  assignedCount: number;
  questions: AdminTestQuestionResponse[];
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface TestAssignmentResponse {
  testId: string;
  addedCount: number;
  totalAssigned: number;
}

export interface AdminAttemptSummaryResponse {
  attemptId: string;
  testId: string;
  studentId: string;
  studentEmail: string;
  studentDepartment: string;
  studentPassingYear: number | null;
  studentDesignation: string;
  status: AttemptStatus;
  strikeCount: number;
  rawScore: number;
  maxScore: number;
  percentage: number;
  passed: boolean;
  startedAt: string;
  submittedAt: string | null;
}

export interface ProctoringEventDto {
  id: string;
  clientEventId: string;
  eventType: ProctoringEventType;
  severity: ProctoringSeverity;
  strikeNumber: number | null;
  detail: string;
  metadata: Record<string, unknown>;
  occurredAt: string;
}

export interface AdminAnswerAuditDto {
  questionId: string;
  questionTitle: string;
  selectedOptionIndex: number | null;
  correctOptionIndex: number;
  isCorrect: boolean | null;
  marksAwarded: number | null;
}

export interface AdminProctoringReportResponse {
  attemptId: string;
  testId: string;
  testTitle: string;
  studentId: string;
  studentEmail: string;
  studentDepartment: string;
  studentPassingYear: number | null;
  studentDesignation: string;
  status: AttemptStatus;
  strikeCount: number;
  maxStrikes: number;
  rawScore: number;
  maxScore: number;
  percentage: number;
  passed: boolean;
  correctCount: number;
  wrongCount: number;
  unansweredCount: number;
  startedAt: string;
  expiresAt: string;
  submittedAt: string | null;
  proctoringSummary: Record<string, unknown>;
  answers: AdminAnswerAuditDto[];
  events: ProctoringEventDto[];
}

export interface StudentTestListItemResponse {
  id: string;
  title: string;
  description: string | null;
  department: string;
  targetPassingYear: number | null;
  durationMinutes: number;
  maxStrikes: number;
  proctoringRequired: boolean;
  questionCount: number;
  totalMarks: number;
  startsAt: string | null;
  endsAt: string | null;
  attemptId: string | null;
  attemptStatus: AttemptStatus | null;
}

export interface StudentTestDetailResponse {
  id: string;
  title: string;
  description: string | null;
  department: string;
  targetPassingYear: number | null;
  durationMinutes: number;
  graceWindowSeconds: number;
  maxStrikes: number;
  passPercentage: number;
  proctoringRequired: boolean;
  questionCount: number;
  totalMarks: number;
  startsAt: string | null;
  endsAt: string | null;
  attemptId: string | null;
  attemptStatus: AttemptStatus | null;
}

export interface StudentQuestionDto {
  questionId: string;
  displayOrder: number;
  title: string;
  prompt: string;
  category: QuestionCategory;
  difficulty: Difficulty;
  options: QuestionOption[];
  marks: number;
  negativeMarks: number;
}

export interface SavedAnswerDto {
  questionId: string;
  selectedOptionIndex: number | null;
  answeredAt: string;
}

export interface AttemptSessionResponse {
  attemptId: string;
  testId: string;
  testTitle: string;
  status: AttemptStatus;
  startedAt: string;
  expiresAt: string;
  graceWindowSeconds: number;
  remainingSeconds: number;
  strikeCount: number;
  maxStrikes: number;
  proctoringRequired: boolean;
  questions: StudentQuestionDto[];
  savedAnswers: SavedAnswerDto[];
}

export interface StartAttemptRequest {
  consentAccepted: boolean;
  systemCheckPassed: boolean;
  roomScanPassed: boolean;
}

export interface SaveAnswerRequest {
  questionId: string;
  selectedOptionIndex: number | null;
}

export interface SaveAnswerResponse {
  attemptId: string;
  questionId: string;
  selectedOptionIndex: number | null;
  answeredAt: string;
  remainingSeconds: number;
}

export interface LogProctoringEventRequest {
  clientEventId: string;
  eventType: ProctoringEventType;
  severity: ProctoringSeverity;
  detail: string;
  clientTimestamp: string;
  metadata: Record<string, unknown>;
}

export interface ProctoringEventResponse {
  eventId: string;
  strikeCount: number;
  maxStrikes: number;
  attemptStatus: AttemptStatus;
  eliminated: boolean;
}

export interface SubmitAttemptRequest {
  finalAnswers: SaveAnswerRequest[];
}

export interface AttemptResultResponse {
  attemptId: string;
  testId: string;
  testTitle: string;
  status: AttemptStatus;
  rawScore: number;
  maxScore: number;
  percentage: number;
  passed: boolean;
  correctCount: number;
  wrongCount: number;
  unansweredCount: number;
  strikeCount: number;
  maxStrikes: number;
  startedAt: string;
  submittedAt: string | null;
}

export interface StudentAttemptSummaryResponse {
  attemptId: string;
  testId: string;
  testTitle: string;
  department: string;
  status: AttemptStatus;
  rawScore: number;
  maxScore: number;
  percentage: number;
  passed: boolean;
  strikeCount: number;
  maxStrikes: number;
  startedAt: string;
  submittedAt: string | null;
}
