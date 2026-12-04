import type { Designation } from "@/modules/auth/types/auth.types";

export type SyncSource = "AUTH" | "APTITUDE" | "COMPILER";
export type SyncStatus =
  | "NEVER_RUN"
  | "RUNNING"
  | "SUCCEEDED"
  | "PARTIAL"
  | "FAILED";
export type ReadinessBand = "READY" | "DEVELOPING" | "AT_RISK";
export type CohortType = "DYNAMIC" | "CURATED";
export type DriveStatus =
  | "DRAFT"
  | "OPEN"
  | "SHORTLISTING"
  | "CLOSED"
  | "ARCHIVED";
export type ShortlistStage =
  | "ELIGIBLE"
  | "SHORTLISTED"
  | "INTERVIEWING"
  | "SELECTED"
  | "REJECTED"
  | "WITHDRAWN";

export interface AnalyticsPagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface SourceSyncStatusDto {
  source: SyncSource;
  status: SyncStatus;
  lastCursorAt: string | null;
  lastSyncStartedAt: string | null;
  lastSyncCompletedAt: string | null;
  recordsSyncedLastRun: number;
  totalRecordsSynced: number;
  lastErrorMessage: string | null;
}

export interface DataFreshnessDto {
  lastSyncedAt: string | null;
  stale: boolean;
  staleThresholdMinutes: number;
  sources: SourceSyncStatusDto[];
}

export interface SyncStatusResponse {
  syncInProgress: boolean;
  nextAllowedSyncAt: string;
  dataFreshness: DataFreshnessDto;
}

export interface ReadinessConfigResponse {
  id: string;
  name: string;
  department: string;
  targetPassingYear: number | null;
  aptitudeWeight: number;
  codingWeight: number;
  consistencyWeight: number;
  minAptitudeTests: number;
  minCodingSolved: number;
  readyThresholdScore: number;
  developingThresholdScore: number;
  active: boolean;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface UpsertReadinessConfigRequest {
  name: string;
  department: string;
  targetPassingYear?: number | null;
  aptitudeWeight: number;
  codingWeight: number;
  consistencyWeight: number;
  minAptitudeTests: number;
  minCodingSolved: number;
  readyThresholdScore: number;
  developingThresholdScore: number;
}

export interface StudentReadinessSummaryResponse {
  studentId: string;
  studentName: string;
  studentEmail: string;
  department: string;
  passingYear: number | null;
  designation: Designation;
  active: boolean;
  aptitudeAttemptsCount: number;
  aptitudePassedCount: number;
  aptitudeAvgPercentage: number;
  aptitudeBestPercentage: number;
  aptitudeTotalStrikes: number;
  aptitudeEliminatedCount: number;
  codingSubmissionsCount: number;
  codingAcceptedSubmissions: number;
  codingProblemsAttempted: number;
  codingProblemsSolved: number;
  codingEasySolved: number;
  codingMediumSolved: number;
  codingHardSolved: number;
  codingAvgScore: number;
  consistencyScore: number;
  overallReadinessScore: number;
  readinessBand: ReadinessBand;
  lastActivityAt: string | null;
  computedAt: string | null;
}

export interface StudentAptitudeAttemptItem {
  attemptId: string;
  testId: string;
  testTitle: string;
  status: string;
  rawScore: number;
  maxScore: number;
  percentage: number;
  passed: boolean;
  strikeCount: number;
  startedAt: string;
  submittedAt: string | null;
}

export interface StudentCodingSubmissionItem {
  submissionId: string;
  problemId: string;
  problemSlug: string;
  problemTitle: string;
  difficulty: string;
  language: string;
  verdict: string;
  passedCases: number;
  totalCases: number;
  scorePercentage: number;
  executionTimeMs: number;
  submittedAt: string;
}

export interface StudentCohortMembershipItem {
  cohortId: string;
  name: string;
  cohortType: CohortType;
  department: string;
  targetPassingYear: number | null;
  addedAt: string;
}

export interface StudentDriveStatusResponse {
  driveId: string;
  companyName: string;
  roleTitle: string;
  description: string | null;
  driveDate: string | null;
  eligibleDepartments: string[];
  targetPassingYear: number;
  minReadinessScore: number;
  minAptitudePercentage: number;
  minCodingSolved: number;
  maxProctoringStrikes: number;
  excludeEliminated: boolean;
  driveStatus: DriveStatus;
  currentlyEligible: boolean;
  shortlistStage: ShortlistStage | null;
  reviewerNotes: string | null;
}

export interface CohortBenchmarksDto {
  department: string;
  passingYear: number | null;
  cohortSize: number;
  avgReadinessScore: number;
  avgAptitudePercentage: number;
  avgCodingSolved: number;
  studentPercentile: number;
  readyCount: number;
  developingCount: number;
  atRiskCount: number;
}

export interface StudentSelfReadinessResponse {
  profile: StudentReadinessSummaryResponse;
  cohortBenchmarks: CohortBenchmarksDto;
  activeConfig: ReadinessConfigResponse;
  recentAptitudeAttempts: StudentAptitudeAttemptItem[];
  recentCodingSubmissions: StudentCodingSubmissionItem[];
  dataFreshness: DataFreshnessDto;
}

export interface StudentReadinessDetailResponse {
  snapshot: StudentReadinessSummaryResponse;
  recentAptitudeAttempts: StudentAptitudeAttemptItem[];
  recentCodingSubmissions: StudentCodingSubmissionItem[];
  cohorts: StudentCohortMembershipItem[];
  drives: StudentDriveStatusResponse[];
}

export interface DepartmentBreakdownDto {
  department: string;
  totalStudents: number;
  readyCount: number;
  developingCount: number;
  atRiskCount: number;
  avgReadinessScore: number;
  avgAptitudePercentage: number;
  avgCodingSolved: number;
}

export interface BandDistributionDto {
  band: ReadinessBand;
  count: number;
  percentage: number;
}

export interface AnalyticsOverviewResponse {
  scopeDepartment: string;
  scopePassingYear: number | null;
  totalStudents: number;
  activeStudents: number;
  readyCount: number;
  developingCount: number;
  atRiskCount: number;
  avgReadinessScore: number;
  avgAptitudePercentage: number;
  avgCodingSolved: number;
  departmentBreakdown: DepartmentBreakdownDto[];
  bandDistribution: BandDistributionDto[];
  dataFreshness: DataFreshnessDto;
}

export interface CohortSummaryResponse {
  id: string;
  name: string;
  description: string | null;
  cohortType: CohortType;
  department: string;
  targetPassingYear: number | null;
  archived: boolean;
  memberCount: number;
  avgReadinessScore: number;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface CohortDetailResponse {
  id: string;
  name: string;
  description: string | null;
  cohortType: CohortType;
  department: string;
  targetPassingYear: number | null;
  filterCriteria: Record<string, unknown>;
  archived: boolean;
  memberCount: number;
  avgReadinessScore: number;
  readyCount: number;
  developingCount: number;
  atRiskCount: number;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCohortRequest {
  name: string;
  description?: string;
  cohortType: CohortType;
  department: string;
  targetPassingYear?: number | null;
  filterCriteria?: Record<string, unknown>;
}

export interface PlacementDriveSummaryResponse {
  id: string;
  companyName: string;
  roleTitle: string;
  driveDate: string | null;
  eligibleDepartments: string[];
  targetPassingYear: number;
  minReadinessScore: number;
  minAptitudePercentage: number;
  minCodingSolved: number;
  maxProctoringStrikes: number;
  excludeEliminated: boolean;
  cohortId: string | null;
  status: DriveStatus;
  shortlistCount: number;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface PlacementDriveDetailResponse {
  id: string;
  companyName: string;
  roleTitle: string;
  description: string | null;
  driveDate: string | null;
  eligibleDepartments: string[];
  targetPassingYear: number;
  minReadinessScore: number;
  minAptitudePercentage: number;
  minCodingSolved: number;
  maxProctoringStrikes: number;
  excludeEliminated: boolean;
  cohortId: string | null;
  status: DriveStatus;
  totalCandidates: number;
  stageCounts: Record<ShortlistStage, number>;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreatePlacementDriveRequest {
  companyName: string;
  roleTitle: string;
  description?: string;
  driveDate?: string | null;
  eligibleDepartments: string[];
  targetPassingYear: number;
  minReadinessScore: number;
  minAptitudePercentage: number;
  minCodingSolved: number;
  maxProctoringStrikes: number;
  excludeEliminated: boolean;
  cohortId?: string | null;
  status?: DriveStatus;
}

export interface DriveShortlistGenerationResponse {
  driveId: string;
  newlyAddedCount: number;
  existingPreservedCount: number;
  ineligibleEvaluatedCount: number;
  totalShortlistCount: number;
  generatedAt: string;
}

export interface DriveShortlistEntryResponse {
  id: string;
  driveId: string;
  studentId: string;
  studentName: string;
  studentEmail: string;
  department: string;
  passingYear: number | null;
  designation: Designation;
  eligibilityMatched: boolean;
  stage: ShortlistStage;
  readinessScoreAtEval: number;
  aptitudeAvgAtEval: number;
  codingSolvedAtEval: number;
  currentReadinessScore: number;
  currentReadinessBand: ReadinessBand;
  reviewerNotes: string | null;
  updatedBy: string;
  updatedAt: string;
}

export interface AnalyticsAuditLogResponse {
  id: string;
  actorId: string;
  actorEmail: string;
  actorDesignation: Designation;
  action: string;
  resourceType: string;
  resourceId: string | null;
  metadata: Record<string, unknown>;
  occurredAt: string;
}
