import { apiClient, getAptitudeApiBaseUrl } from "@/lib/apiClient";
import type {
  AdminAttemptSummaryResponse,
  AdminProctoringReportResponse,
  AdminQuestionResponse,
  AdminTestDetailResponse,
  AdminTestSummaryResponse,
  AttemptResultResponse,
  AttemptSessionResponse,
  AttemptStatus,
  BulkImportResponse,
  CreateQuestionRequest,
  CreateTestRequest,
  Difficulty,
  LogProctoringEventRequest,
  PagedResponse,
  ProctoringEventResponse,
  QuestionCategory,
  SaveAnswerRequest,
  SaveAnswerResponse,
  StartAttemptRequest,
  StudentAttemptSummaryResponse,
  StudentTestDetailResponse,
  StudentTestListItemResponse,
  SubmitAttemptRequest,
  TestAssignmentResponse,
  TestStatus,
} from "@/modules/aptitude/types/aptitude.types";

function withAptitudeBase() {
  return { baseUrl: getAptitudeApiBaseUrl() };
}

/**
 * Typed REST client for `services/aptitude-service` (`/api/v1/aptitude/**`),
 * sharing Core Auth in-memory Bearer injection and single-flight 401 refresh retry.
 */
export const aptitudeService = {
  // ---------------------------------------------------------------------------
  // Student endpoints
  // ---------------------------------------------------------------------------
  listEligibleTests(): Promise<StudentTestListItemResponse[]> {
    return apiClient.get<StudentTestListItemResponse[]>(
      "/api/v1/aptitude/tests",
      withAptitudeBase()
    );
  },

  getTestDetail(testId: string): Promise<StudentTestDetailResponse> {
    return apiClient.get<StudentTestDetailResponse>(
      `/api/v1/aptitude/tests/${encodeURIComponent(testId)}`,
      withAptitudeBase()
    );
  },

  startOrResumeAttempt(
    testId: string,
    payload: StartAttemptRequest
  ): Promise<AttemptSessionResponse> {
    return apiClient.post<AttemptSessionResponse>(
      `/api/v1/aptitude/tests/${encodeURIComponent(testId)}/attempts/start`,
      payload,
      withAptitudeBase()
    );
  },

  saveAnswer(
    attemptId: string,
    payload: SaveAnswerRequest
  ): Promise<SaveAnswerResponse> {
    return apiClient.put<SaveAnswerResponse>(
      `/api/v1/aptitude/attempts/${encodeURIComponent(attemptId)}/answers`,
      payload,
      withAptitudeBase()
    );
  },

  logProctoringEvent(
    attemptId: string,
    payload: LogProctoringEventRequest
  ): Promise<ProctoringEventResponse> {
    return apiClient.post<ProctoringEventResponse>(
      `/api/v1/aptitude/attempts/${encodeURIComponent(attemptId)}/proctoring-events`,
      payload,
      withAptitudeBase()
    );
  },

  submitAttempt(
    attemptId: string,
    payload: SubmitAttemptRequest
  ): Promise<AttemptResultResponse> {
    return apiClient.post<AttemptResultResponse>(
      `/api/v1/aptitude/attempts/${encodeURIComponent(attemptId)}/submit`,
      payload,
      withAptitudeBase()
    );
  },

  getAttemptResult(attemptId: string): Promise<AttemptResultResponse> {
    return apiClient.get<AttemptResultResponse>(
      `/api/v1/aptitude/attempts/${encodeURIComponent(attemptId)}/result`,
      withAptitudeBase()
    );
  },

  listMyAttempts(): Promise<StudentAttemptSummaryResponse[]> {
    return apiClient.get<StudentAttemptSummaryResponse[]>(
      "/api/v1/aptitude/attempts/me",
      withAptitudeBase()
    );
  },

  // ---------------------------------------------------------------------------
  // Staff / Admin endpoints
  // ---------------------------------------------------------------------------
  listQuestions(params?: {
    category?: QuestionCategory;
    difficulty?: Difficulty;
    active?: boolean;
    page?: number;
    size?: number;
  }): Promise<PagedResponse<AdminQuestionResponse>> {
    const query = new URLSearchParams();
    if (params?.category) query.set("category", params.category);
    if (params?.difficulty) query.set("difficulty", params.difficulty);
    if (typeof params?.active === "boolean") {
      query.set("active", String(params.active));
    }
    if (typeof params?.page === "number") query.set("page", String(params.page));
    if (typeof params?.size === "number") query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<PagedResponse<AdminQuestionResponse>>(
      `/api/v1/aptitude/admin/questions${qs ? `?${qs}` : ""}`,
      withAptitudeBase()
    );
  },

  createQuestion(
    payload: CreateQuestionRequest
  ): Promise<AdminQuestionResponse> {
    return apiClient.post<AdminQuestionResponse>(
      "/api/v1/aptitude/admin/questions",
      payload,
      withAptitudeBase()
    );
  },

  bulkImportQuestions(
    questions: CreateQuestionRequest[]
  ): Promise<BulkImportResponse> {
    return apiClient.post<BulkImportResponse>(
      "/api/v1/aptitude/admin/questions/bulk",
      { questions },
      withAptitudeBase()
    );
  },

  deleteQuestion(questionId: string): Promise<void> {
    return apiClient.delete<void>(
      `/api/v1/aptitude/admin/questions/${encodeURIComponent(questionId)}`,
      withAptitudeBase()
    );
  },

  listAdminTests(params?: {
    status?: TestStatus;
    department?: string;
    page?: number;
    size?: number;
  }): Promise<PagedResponse<AdminTestSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.status) query.set("status", params.status);
    if (params?.department) query.set("department", params.department);
    if (typeof params?.page === "number") query.set("page", String(params.page));
    if (typeof params?.size === "number") query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<PagedResponse<AdminTestSummaryResponse>>(
      `/api/v1/aptitude/admin/tests${qs ? `?${qs}` : ""}`,
      withAptitudeBase()
    );
  },

  createTest(payload: CreateTestRequest): Promise<AdminTestDetailResponse> {
    return apiClient.post<AdminTestDetailResponse>(
      "/api/v1/aptitude/admin/tests",
      payload,
      withAptitudeBase()
    );
  },

  publishTest(testId: string): Promise<AdminTestDetailResponse> {
    return apiClient.post<AdminTestDetailResponse>(
      `/api/v1/aptitude/admin/tests/${encodeURIComponent(testId)}/publish`,
      {},
      withAptitudeBase()
    );
  },

  archiveTest(testId: string): Promise<AdminTestDetailResponse> {
    return apiClient.post<AdminTestDetailResponse>(
      `/api/v1/aptitude/admin/tests/${encodeURIComponent(testId)}/archive`,
      {},
      withAptitudeBase()
    );
  },

  assignCandidates(
    testId: string,
    emails: string[]
  ): Promise<TestAssignmentResponse> {
    return apiClient.post<TestAssignmentResponse>(
      `/api/v1/aptitude/admin/tests/${encodeURIComponent(testId)}/assignments`,
      { emails },
      withAptitudeBase()
    );
  },

  listTestAttempts(
    testId: string,
    params?: { status?: AttemptStatus; page?: number; size?: number }
  ): Promise<PagedResponse<AdminAttemptSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.status) query.set("status", params.status);
    if (typeof params?.page === "number") query.set("page", String(params.page));
    if (typeof params?.size === "number") query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<PagedResponse<AdminAttemptSummaryResponse>>(
      `/api/v1/aptitude/admin/tests/${encodeURIComponent(testId)}/attempts${qs ? `?${qs}` : ""}`,
      withAptitudeBase()
    );
  },

  getAttemptReport(attemptId: string): Promise<AdminProctoringReportResponse> {
    return apiClient.get<AdminProctoringReportResponse>(
      `/api/v1/aptitude/admin/attempts/${encodeURIComponent(attemptId)}/report`,
      withAptitudeBase()
    );
  },
};
