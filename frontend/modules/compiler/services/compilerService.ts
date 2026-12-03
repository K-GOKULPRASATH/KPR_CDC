import { apiClient, getCompilerApiBaseUrl } from "@/lib/apiClient";
import type {
  AdminCodingProblemDetailResponse,
  AdminCodingProblemSummaryResponse,
  AdminSubmissionDetailResponse,
  AdminSubmissionSummaryResponse,
  CompilerPagedResponse,
  CreateCodingProblemRequest,
  ProblemDifficulty,
  ProblemStatus,
  ProgrammingLanguage,
  RunCodeRequest,
  RunCodeResponse,
  StudentCodingProblemDetailResponse,
  StudentCodingProblemSummaryResponse,
  StudentSubmissionDetailResponse,
  StudentSubmissionSummaryResponse,
  SubmissionVerdict,
  SubmitCodeRequest,
  UpdateCodingProblemRequest,
} from "../types/compiler.types";

function withCompilerBase() {
  return { baseUrl: getCompilerApiBaseUrl() };
}

function compilerPath(path: string): string {
  return `/api/v1/compiler${path}`;
}

export const compilerService = {
  listStudentProblems(params?: {
    difficulty?: ProblemDifficulty;
    search?: string;
    page?: number;
    size?: number;
  }): Promise<CompilerPagedResponse<StudentCodingProblemSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.difficulty) query.set("difficulty", params.difficulty);
    if (params?.search) query.set("search", params.search);
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<
      CompilerPagedResponse<StudentCodingProblemSummaryResponse>
    >(compilerPath(`/problems${qs ? `?${qs}` : ""}`), withCompilerBase());
  },

  getStudentProblem(
    problemId: string
  ): Promise<StudentCodingProblemDetailResponse> {
    return apiClient.get<StudentCodingProblemDetailResponse>(
      compilerPath(`/problems/${encodeURIComponent(problemId)}`),
      withCompilerBase()
    );
  },

  runCode(
    problemId: string,
    payload: RunCodeRequest
  ): Promise<RunCodeResponse> {
    return apiClient.post<RunCodeResponse>(
      compilerPath(`/problems/${encodeURIComponent(problemId)}/run`),
      payload,
      withCompilerBase()
    );
  },

  submitCode(
    problemId: string,
    payload: SubmitCodeRequest
  ): Promise<StudentSubmissionDetailResponse> {
    return apiClient.post<StudentSubmissionDetailResponse>(
      compilerPath(`/problems/${encodeURIComponent(problemId)}/submit`),
      payload,
      withCompilerBase()
    );
  },

  listStudentProblemSubmissions(
    problemId: string
  ): Promise<StudentSubmissionSummaryResponse[]> {
    return apiClient.get<StudentSubmissionSummaryResponse[]>(
      compilerPath(`/problems/${encodeURIComponent(problemId)}/submissions`),
      withCompilerBase()
    );
  },

  listMySubmissions(params?: {
    problemId?: string;
    page?: number;
    size?: number;
  }): Promise<CompilerPagedResponse<StudentSubmissionSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.problemId) query.set("problemId", params.problemId);
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<
      CompilerPagedResponse<StudentSubmissionSummaryResponse>
    >(compilerPath(`/submissions/me${qs ? `?${qs}` : ""}`), withCompilerBase());
  },

  getMySubmissionDetail(
    submissionId: string
  ): Promise<StudentSubmissionDetailResponse> {
    return apiClient.get<StudentSubmissionDetailResponse>(
      compilerPath(`/submissions/${encodeURIComponent(submissionId)}`),
      withCompilerBase()
    );
  },

  listAdminProblems(params?: {
    status?: ProblemStatus;
    difficulty?: ProblemDifficulty;
    department?: string;
    active?: boolean;
    page?: number;
    size?: number;
  }): Promise<CompilerPagedResponse<AdminCodingProblemSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.status) query.set("status", params.status);
    if (params?.difficulty) query.set("difficulty", params.difficulty);
    if (params?.department) query.set("department", params.department);
    if (params?.active !== undefined) {
      query.set("active", String(params.active));
    }
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<
      CompilerPagedResponse<AdminCodingProblemSummaryResponse>
    >(compilerPath(`/admin/problems${qs ? `?${qs}` : ""}`), withCompilerBase());
  },

  getAdminProblem(
    problemId: string
  ): Promise<AdminCodingProblemDetailResponse> {
    return apiClient.get<AdminCodingProblemDetailResponse>(
      compilerPath(`/admin/problems/${encodeURIComponent(problemId)}`),
      withCompilerBase()
    );
  },

  createProblem(
    payload: CreateCodingProblemRequest
  ): Promise<AdminCodingProblemDetailResponse> {
    return apiClient.post<AdminCodingProblemDetailResponse>(
      compilerPath("/admin/problems"),
      payload,
      withCompilerBase()
    );
  },

  updateProblem(
    problemId: string,
    payload: UpdateCodingProblemRequest
  ): Promise<AdminCodingProblemDetailResponse> {
    return apiClient.put<AdminCodingProblemDetailResponse>(
      compilerPath(`/admin/problems/${encodeURIComponent(problemId)}`),
      payload,
      withCompilerBase()
    );
  },

  publishProblem(
    problemId: string
  ): Promise<AdminCodingProblemDetailResponse> {
    return apiClient.post<AdminCodingProblemDetailResponse>(
      compilerPath(`/admin/problems/${encodeURIComponent(problemId)}/publish`),
      undefined,
      withCompilerBase()
    );
  },

  archiveProblem(
    problemId: string
  ): Promise<AdminCodingProblemDetailResponse> {
    return apiClient.post<AdminCodingProblemDetailResponse>(
      compilerPath(`/admin/problems/${encodeURIComponent(problemId)}/archive`),
      undefined,
      withCompilerBase()
    );
  },

  listAdminProblemSubmissions(
    problemId: string,
    params?: {
      verdict?: SubmissionVerdict;
      language?: ProgrammingLanguage;
      department?: string;
      passingYear?: number;
      page?: number;
      size?: number;
    }
  ): Promise<CompilerPagedResponse<AdminSubmissionSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.verdict) query.set("verdict", params.verdict);
    if (params?.language) query.set("language", params.language);
    if (params?.department) query.set("department", params.department);
    if (params?.passingYear !== undefined) {
      query.set("passingYear", String(params.passingYear));
    }
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<
      CompilerPagedResponse<AdminSubmissionSummaryResponse>
    >(
      compilerPath(
        `/admin/problems/${encodeURIComponent(problemId)}/submissions${
          qs ? `?${qs}` : ""
        }`
      ),
      withCompilerBase()
    );
  },

  getAdminSubmissionDetail(
    submissionId: string
  ): Promise<AdminSubmissionDetailResponse> {
    return apiClient.get<AdminSubmissionDetailResponse>(
      compilerPath(`/admin/submissions/${encodeURIComponent(submissionId)}`),
      withCompilerBase()
    );
  },
};
