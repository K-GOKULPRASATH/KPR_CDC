import { apiClient, getAnalyticsApiBaseUrl } from "@/lib/apiClient";
import type {
  AnalyticsAuditLogResponse,
  AnalyticsOverviewResponse,
  AnalyticsPagedResponse,
  CohortDetailResponse,
  CohortSummaryResponse,
  CohortType,
  CreateCohortRequest,
  CreatePlacementDriveRequest,
  DriveShortlistEntryResponse,
  DriveShortlistGenerationResponse,
  DriveStatus,
  PlacementDriveDetailResponse,
  PlacementDriveSummaryResponse,
  ReadinessBand,
  ReadinessConfigResponse,
  ShortlistStage,
  StudentDriveStatusResponse,
  StudentReadinessDetailResponse,
  StudentReadinessSummaryResponse,
  StudentSelfReadinessResponse,
  SyncStatusResponse,
  UpsertReadinessConfigRequest,
} from "../types/analytics.types";

function withAnalyticsBase() {
  return { baseUrl: getAnalyticsApiBaseUrl() };
}

function analyticsPath(path: string): string {
  return `/api/v1/analytics${path}`;
}

function triggerBrowserDownload(blob: Blob, filename: string): void {
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = objectUrl;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
}

export const analyticsService = {
  getMyReadiness(): Promise<StudentSelfReadinessResponse> {
    return apiClient.get<StudentSelfReadinessResponse>(
      analyticsPath("/me/readiness"),
      withAnalyticsBase()
    );
  },

  getMyDrives(params?: {
    page?: number;
    size?: number;
  }): Promise<AnalyticsPagedResponse<StudentDriveStatusResponse>> {
    const query = new URLSearchParams();
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<AnalyticsPagedResponse<StudentDriveStatusResponse>>(
      analyticsPath(`/me/drives${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
  },

  getOverview(params?: {
    department?: string;
    passingYear?: number;
  }): Promise<AnalyticsOverviewResponse> {
    const query = new URLSearchParams();
    if (params?.department) query.set("department", params.department);
    if (params?.passingYear !== undefined) {
      query.set("passingYear", String(params.passingYear));
    }
    const qs = query.toString();
    return apiClient.get<AnalyticsOverviewResponse>(
      analyticsPath(`/overview${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
  },

  listStudents(params?: {
    department?: string;
    passingYear?: number;
    readinessBand?: ReadinessBand;
    search?: string;
    sortBy?: string;
    sortDir?: "asc" | "desc";
    page?: number;
    size?: number;
  }): Promise<AnalyticsPagedResponse<StudentReadinessSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.department) query.set("department", params.department);
    if (params?.passingYear !== undefined) {
      query.set("passingYear", String(params.passingYear));
    }
    if (params?.readinessBand) query.set("readinessBand", params.readinessBand);
    if (params?.search) query.set("search", params.search);
    if (params?.sortBy) query.set("sortBy", params.sortBy);
    if (params?.sortDir) query.set("sortDir", params.sortDir);
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<AnalyticsPagedResponse<StudentReadinessSummaryResponse>>(
      analyticsPath(`/students${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
  },

  getStudentDetail(studentId: string): Promise<StudentReadinessDetailResponse> {
    return apiClient.get<StudentReadinessDetailResponse>(
      analyticsPath(`/students/${encodeURIComponent(studentId)}`),
      withAnalyticsBase()
    );
  },

  listCohorts(params?: {
    department?: string;
    passingYear?: number;
    cohortType?: CohortType;
    archived?: boolean;
    page?: number;
    size?: number;
  }): Promise<AnalyticsPagedResponse<CohortSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.department) query.set("department", params.department);
    if (params?.passingYear !== undefined) {
      query.set("passingYear", String(params.passingYear));
    }
    if (params?.cohortType) query.set("cohortType", params.cohortType);
    if (params?.archived !== undefined) {
      query.set("archived", String(params.archived));
    }
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<AnalyticsPagedResponse<CohortSummaryResponse>>(
      analyticsPath(`/cohorts${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
  },

  createCohort(payload: CreateCohortRequest): Promise<CohortDetailResponse> {
    return apiClient.post<CohortDetailResponse>(
      analyticsPath("/cohorts"),
      payload,
      withAnalyticsBase()
    );
  },

  getCohort(cohortId: string): Promise<CohortDetailResponse> {
    return apiClient.get<CohortDetailResponse>(
      analyticsPath(`/cohorts/${encodeURIComponent(cohortId)}`),
      withAnalyticsBase()
    );
  },

  listCohortMembers(
    cohortId: string,
    page = 0,
    size = 20
  ): Promise<AnalyticsPagedResponse<StudentReadinessSummaryResponse>> {
    return apiClient.get<AnalyticsPagedResponse<StudentReadinessSummaryResponse>>(
      analyticsPath(
        `/cohorts/${encodeURIComponent(cohortId)}/members?page=${page}&size=${size}`
      ),
      withAnalyticsBase()
    );
  },

  updateCohortMembers(
    cohortId: string,
    payload: { addStudentIds?: string[]; removeStudentIds?: string[]; notes?: string }
  ): Promise<CohortDetailResponse> {
    return apiClient.post<CohortDetailResponse>(
      analyticsPath(`/cohorts/${encodeURIComponent(cohortId)}/members`),
      payload,
      withAnalyticsBase()
    );
  },

  listDrives(params?: {
    status?: DriveStatus;
    targetPassingYear?: number;
    department?: string;
    page?: number;
    size?: number;
  }): Promise<AnalyticsPagedResponse<PlacementDriveSummaryResponse>> {
    const query = new URLSearchParams();
    if (params?.status) query.set("status", params.status);
    if (params?.targetPassingYear !== undefined) {
      query.set("targetPassingYear", String(params.targetPassingYear));
    }
    if (params?.department) query.set("department", params.department);
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<AnalyticsPagedResponse<PlacementDriveSummaryResponse>>(
      analyticsPath(`/drives${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
  },

  createDrive(
    payload: CreatePlacementDriveRequest
  ): Promise<PlacementDriveDetailResponse> {
    return apiClient.post<PlacementDriveDetailResponse>(
      analyticsPath("/drives"),
      payload,
      withAnalyticsBase()
    );
  },

  getDrive(driveId: string): Promise<PlacementDriveDetailResponse> {
    return apiClient.get<PlacementDriveDetailResponse>(
      analyticsPath(`/drives/${encodeURIComponent(driveId)}`),
      withAnalyticsBase()
    );
  },

  generateDriveShortlist(
    driveId: string
  ): Promise<DriveShortlistGenerationResponse> {
    return apiClient.post<DriveShortlistGenerationResponse>(
      analyticsPath(`/drives/${encodeURIComponent(driveId)}/shortlists/generate`),
      {},
      withAnalyticsBase()
    );
  },

  listDriveShortlist(
    driveId: string,
    params?: {
      stage?: ShortlistStage;
      department?: string;
      page?: number;
      size?: number;
    }
  ): Promise<AnalyticsPagedResponse<DriveShortlistEntryResponse>> {
    const query = new URLSearchParams();
    if (params?.stage) query.set("stage", params.stage);
    if (params?.department) query.set("department", params.department);
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<AnalyticsPagedResponse<DriveShortlistEntryResponse>>(
      analyticsPath(
        `/drives/${encodeURIComponent(driveId)}/shortlists${qs ? `?${qs}` : ""}`
      ),
      withAnalyticsBase()
    );
  },

  updateShortlistStage(
    driveId: string,
    studentId: string,
    payload: { stage: ShortlistStage; reviewerNotes?: string }
  ): Promise<DriveShortlistEntryResponse> {
    return apiClient.patch<DriveShortlistEntryResponse>(
      analyticsPath(
        `/drives/${encodeURIComponent(driveId)}/shortlists/${encodeURIComponent(studentId)}`
      ),
      payload,
      withAnalyticsBase()
    );
  },

  listReadinessConfigs(): Promise<ReadinessConfigResponse[]> {
    return apiClient.get<ReadinessConfigResponse[]>(
      analyticsPath("/config/readiness"),
      withAnalyticsBase()
    );
  },

  upsertReadinessConfig(
    payload: UpsertReadinessConfigRequest
  ): Promise<ReadinessConfigResponse> {
    return apiClient.put<ReadinessConfigResponse>(
      analyticsPath("/config/readiness"),
      payload,
      withAnalyticsBase()
    );
  },

  getSyncStatus(): Promise<SyncStatusResponse> {
    return apiClient.get<SyncStatusResponse>(
      analyticsPath("/sync/status"),
      withAnalyticsBase()
    );
  },

  triggerSync(force = false): Promise<SyncStatusResponse> {
    return apiClient.post<SyncStatusResponse>(
      analyticsPath(`/sync?force=${force ? "true" : "false"}`),
      {},
      withAnalyticsBase()
    );
  },

  listAuditLogs(params?: {
    action?: string;
    page?: number;
    size?: number;
  }): Promise<AnalyticsPagedResponse<AnalyticsAuditLogResponse>> {
    const query = new URLSearchParams();
    if (params?.action) query.set("action", params.action);
    if (params?.page !== undefined) query.set("page", String(params.page));
    if (params?.size !== undefined) query.set("size", String(params.size));
    const qs = query.toString();
    return apiClient.get<AnalyticsPagedResponse<AnalyticsAuditLogResponse>>(
      analyticsPath(`/audit-logs${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
  },

  async downloadReadinessCsv(params?: {
    department?: string;
    passingYear?: number;
    readinessBand?: ReadinessBand;
    cohortId?: string;
  }): Promise<void> {
    const query = new URLSearchParams();
    if (params?.department) query.set("department", params.department);
    if (params?.passingYear !== undefined) {
      query.set("passingYear", String(params.passingYear));
    }
    if (params?.readinessBand) query.set("readinessBand", params.readinessBand);
    if (params?.cohortId) query.set("cohortId", params.cohortId);
    const qs = query.toString();
    const { blob, filename } = await apiClient.downloadBlob(
      analyticsPath(`/exports/readiness.csv${qs ? `?${qs}` : ""}`),
      withAnalyticsBase()
    );
    triggerBrowserDownload(blob, filename ?? "kpr-pip-readiness-report.csv");
  },

  async downloadDriveShortlistCsv(
    driveId: string,
    params?: { stage?: ShortlistStage; department?: string }
  ): Promise<void> {
    const query = new URLSearchParams();
    if (params?.stage) query.set("stage", params.stage);
    if (params?.department) query.set("department", params.department);
    const qs = query.toString();
    const { blob, filename } = await apiClient.downloadBlob(
      analyticsPath(
        `/exports/drives/${encodeURIComponent(driveId)}/shortlist.csv${qs ? `?${qs}` : ""}`
      ),
      withAnalyticsBase()
    );
    triggerBrowserDownload(
      blob,
      filename ?? `kpr-pip-drive-${driveId}-shortlist.csv`
    );
  },
};
