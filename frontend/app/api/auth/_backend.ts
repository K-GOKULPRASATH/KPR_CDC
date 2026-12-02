import { NextResponse } from "next/server";
import { SESSION_COOKIE_NAME } from "@/lib/auth/routeConfig";
import type {
  BackendAuthResponse,
  ProblemDetail,
  SessionAuthResponse,
} from "@/modules/auth/types/auth.types";

const REFRESH_COOKIE_MAX_AGE_SECONDS = 60 * 60 * 24 * 7;
const DEFAULT_BACKEND_URL = "http://localhost:8081";

function getCookieOptions(maxAge: number) {
  return {
    httpOnly: true,
    sameSite: "lax" as const,
    path: "/",
    secure: process.env.NODE_ENV === "production",
    maxAge,
  };
}

/**
 * Resolves the upstream Spring Boot base URL for server-side BFF requests.
 */
export function getBackendBaseUrl(): string {
  const raw =
    process.env.BACKEND_API_URL ||
    process.env.NEXT_PUBLIC_API_URL ||
    DEFAULT_BACKEND_URL;
  return raw.replace(/\/+$/, "");
}

/**
 * Sets the first-party HttpOnly refresh token cookie on a BFF response.
 */
export function setRefreshCookie(
  response: NextResponse,
  refreshToken: string
): void {
  response.cookies.set(
    SESSION_COOKIE_NAME,
    refreshToken,
    getCookieOptions(REFRESH_COOKIE_MAX_AGE_SECONDS)
  );
}

/**
 * Clears the first-party HttpOnly refresh token cookie on a BFF response.
 */
export function clearRefreshCookie(response: NextResponse): void {
  response.cookies.set(SESSION_COOKIE_NAME, "", getCookieOptions(0));
}

/**
 * Builds a uniform RFC 7807 ProblemDetail NextResponse for BFF-level errors.
 */
export function buildProblemResponse(
  status: number,
  errorCode: string,
  title: string,
  detail: string,
  instance?: string
): NextResponse {
  const slug = errorCode.toLowerCase().replace(/_/g, "-");
  const problem: ProblemDetail = {
    type: `https://kpr-pip.local/problems/${slug}`,
    title,
    status,
    detail,
    ...(instance ? { instance } : {}),
    timestamp: new Date().toISOString(),
    errorCode,
  };

  return NextResponse.json(problem, {
    status,
    headers: {
      "Content-Type": "application/problem+json",
    },
  });
}

/**
 * Safely reads and parses a JSON request body, returning null if malformed.
 */
export async function readJsonBody(
  request: Request
): Promise<Record<string, unknown> | null> {
  try {
    const parsed: unknown = await request.json();
    if (parsed !== null && typeof parsed === "object" && !Array.isArray(parsed)) {
      return parsed as Record<string, unknown>;
    }
    return null;
  } catch {
    return null;
  }
}

/**
 * Sends a JSON POST request to Spring Boot, returning null if the upstream is unreachable.
 */
export async function postToBackend(
  backendPath: string,
  payload: unknown
): Promise<Response | null> {
  try {
    return await fetch(`${getBackendBaseUrl()}${backendPath}`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json, application/problem+json",
      },
      body: JSON.stringify(payload),
      cache: "no-store",
    });
  } catch {
    return null;
  }
}

/**
 * Forwards an upstream Spring Boot error response (typically RFC 7807 ProblemDetail).
 */
export async function forwardBackendError(
  backendResponse: Response,
  instance?: string
): Promise<NextResponse> {
  const contentType =
    backendResponse.headers.get("content-type") ?? "application/problem+json";

  try {
    const text = await backendResponse.text();
    if (text) {
      const parsed: unknown = JSON.parse(text);
      if (parsed !== null && typeof parsed === "object") {
        return NextResponse.json(parsed as ProblemDetail, {
          status: backendResponse.status,
          headers: { "Content-Type": contentType },
        });
      }
    }
  } catch {
    // Fall through to structured ProblemDetail wrapper when upstream payload is non-JSON.
  }

  return buildProblemResponse(
    backendResponse.status,
    "UPSTREAM_ERROR",
    "Upstream Service Error",
    backendResponse.statusText || "Authentication service returned an error.",
    instance
  );
}

function parseBackendAuthResponse(value: unknown): BackendAuthResponse | null {
  if (value === null || typeof value !== "object" || Array.isArray(value)) {
    return null;
  }

  const record = value as Record<string, unknown>;
  if (
    typeof record.accessToken !== "string" ||
    record.accessToken.trim().length === 0 ||
    typeof record.refreshToken !== "string" ||
    record.refreshToken.trim().length === 0 ||
    typeof record.expiresIn !== "number" ||
    !Number.isFinite(record.expiresIn) ||
    record.user === null ||
    typeof record.user !== "object" ||
    Array.isArray(record.user)
  ) {
    return null;
  }

  const tokenType =
    typeof record.tokenType === "string" && record.tokenType.trim().length > 0
      ? record.tokenType
      : "Bearer";

  return {
    accessToken: record.accessToken,
    refreshToken: record.refreshToken,
    tokenType,
    expiresIn: record.expiresIn,
    user: record.user as BackendAuthResponse["user"],
  };
}

/**
 * Proxies a token-issuing Spring Boot auth endpoint (register/login/refresh),
 * storing the refresh token in an HttpOnly cookie and stripping it from JSON output.
 */
export async function proxyAuthTokenEndpoint(
  backendPath: string,
  payload: unknown,
  options: {
    instance: string;
    clearCookieOnAuthFailure?: boolean;
  }
): Promise<NextResponse> {
  const backendResponse = await postToBackend(backendPath, payload);

  if (!backendResponse) {
    return buildProblemResponse(
      502,
      "BACKEND_UNREACHABLE",
      "Bad Gateway",
      "Authentication service is currently unavailable.",
      options.instance
    );
  }

  if (!backendResponse.ok) {
    const errorResponse = await forwardBackendError(
      backendResponse,
      options.instance
    );
    if (
      options.clearCookieOnAuthFailure &&
      (backendResponse.status === 401 || backendResponse.status === 403)
    ) {
      clearRefreshCookie(errorResponse);
    }
    return errorResponse;
  }

  let rawPayload: unknown;
  try {
    rawPayload = await backendResponse.json();
  } catch {
    return buildProblemResponse(
      502,
      "INVALID_UPSTREAM_RESPONSE",
      "Bad Gateway",
      "Authentication service returned an invalid response.",
      options.instance
    );
  }

  const authPayload = parseBackendAuthResponse(rawPayload);
  if (!authPayload) {
    return buildProblemResponse(
      502,
      "INVALID_UPSTREAM_RESPONSE",
      "Bad Gateway",
      "Authentication service returned an invalid response.",
      options.instance
    );
  }

  const sessionBody: SessionAuthResponse = {
    accessToken: authPayload.accessToken,
    tokenType: authPayload.tokenType,
    expiresIn: authPayload.expiresIn,
    user: authPayload.user,
  };

  const response = NextResponse.json(sessionBody, {
    status: backendResponse.status,
  });
  setRefreshCookie(response, authPayload.refreshToken);
  return response;
}
