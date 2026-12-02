/**
 * Authorization roles supported by KPR-PIP Core Auth.
 */
export type Role = "STUDENT" | "STAFF" | "ADMIN";

/**
 * Public user profile returned by Core Auth endpoints (`UserResponse` DTO).
 */
export interface UserResponse {
  id: string;
  name: string;
  email: string;
  role: Role;
  department: string;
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
 */
export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
  role: Role;
  department: string;
}

/**
 * Login payload matching Spring Boot `LoginRequest` DTO.
 */
export interface LoginRequest {
  email: string;
  password: string;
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
