/**
 * Authorization roles supported by KPR-PIP Core Auth.
 */
export type Role = "STUDENT" | "STAFF" | "ADMIN";

/**
 * Institutional designations resolved from `@kpriet.ac.in` email patterns
 * and registration context.
 */
export type Designation =
  | "REGULAR_STUDENT"
  | "LATERAL_STUDENT"
  | "DEPARTMENT_COORDINATOR"
  | "PLACEMENT_OFFICER"
  | "TECHNICAL_TRAINER"
  | "DEPARTMENT_OFFICE"
  | "DIRECTOR_OF_PLACEMENT"
  | "PLATFORM_ADMIN";

/**
 * Public user profile returned by Core Auth endpoints (`UserResponse` DTO).
 */
export interface UserResponse {
  id: string;
  name: string;
  email: string;
  role: Role;
  designation: Designation;
  department: string;
  passingYear: number | null;
  active: boolean;
  createdAt: string;
}

/**
 * Full authentication payload returned by Spring Boot (`AuthResponse` DTO).
 * Used server-side in BFF Route Handlers before stripping `refreshToken`.
 */
export interface BackendAuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserResponse;
}

/**
 * Browser-safe authentication payload returned by Next.js `/api/auth/*` BFF routes.
 * The refresh token is stored exclusively in an HttpOnly cookie.
 */
export interface SessionAuthResponse {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
  user: UserResponse;
}

/**
 * Registration payload matching Spring Boot `RegisterRequest` DTO.
 * Role and designation are derived server-side from the `@kpriet.ac.in` email pattern.
 */
export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
  department?: string;
  designation?: Designation;
}

/**
 * Login payload matching Spring Boot `LoginRequest` DTO.
 */
export interface LoginRequest {
  email: string;
  password: string;
}

/**
 * Administrative access update payload matching Spring Boot `UpdateUserAccessRequest`.
 */
export interface UpdateUserAccessRequest {
  active: boolean;
  role?: Role;
  designation?: Designation;
  department?: string;
  passingYear?: number | null;
}

/**
 * RFC 7807 ProblemDetail payload produced by Spring Boot `ProblemDetailFactory`
 * and Next.js BFF fallback error responses.
 */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  timestamp?: string;
  errorCode?: string;
  fieldErrors?: Record<string, string>;
}

/**
 * Typed error representing an RFC 7807 ProblemDetail or network failure.
 */
export class ApiError extends Error {
  readonly status: number;
  readonly errorCode: string;
  readonly detail: string;
  readonly fieldErrors: Record<string, string>;
  readonly problem?: ProblemDetail;

  constructor(
    problem: ProblemDetail,
    fallbackStatus = 500,
    fallbackMessage = "An unexpected error occurred."
  ) {
    const status =
      typeof problem.status === "number" ? problem.status : fallbackStatus;
    const detail = problem.detail ?? problem.title ?? fallbackMessage;
    super(detail);
    this.name = "ApiError";
    this.status = status;
    this.errorCode = problem.errorCode ?? "UNKNOWN_ERROR";
    this.detail = detail;
    this.fieldErrors = problem.fieldErrors ?? {};
    this.problem = problem;
    Object.setPrototypeOf(this, new.target.prototype);
  }
}
