import {
  ApiError,
  type ProblemDetail,
  type SessionAuthResponse,
} from "@/modules/auth/types/auth.types";

const DEFAULT_API_URL = "http://localhost:8081";
const DEFAULT_APTITUDE_API_URL = "http://localhost:8082";
const DEFAULT_COMPILER_API_URL = "http://localhost:8083";
const DEFAULT_ANALYTICS_API_URL = "http://localhost:8084";

let accessToken: string | null = null;
let refreshPromise: Promise<SessionAuthResponse> | null = null;
let unauthorizedHandler: (() => void) | null = null;

export interface ApiRequestOptions extends Omit<RequestInit, "body"> {
  body?: unknown;
  skipAuthRetry?: boolean;
  baseUrl?: string;
}

/**
 * Returns the current in-memory Bearer access token, if any.
 */
export function getAccessToken(): string | null {
  return accessToken;
}

/**
 * Stores a fresh Bearer access token in memory.
 */
export function setAccessToken(token: string | null): void {
  accessToken = token;
}

/**
 * Clears the in-memory Bearer access token.
 */
export function clearAccessToken(): void {
  accessToken = null;
}

/**
 * Registers a callback invoked when an authenticated request fails after refresh recovery.
 */
export function setUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
}

function getApiBaseUrl(): string {
  const raw = process.env.NEXT_PUBLIC_API_URL || DEFAULT_API_URL;
  return raw.replace(/\/+$/, "");
}

/**
 * Resolves the Aptitude & Proctoring microservice base URL (`NEXT_PUBLIC_APTITUDE_API_URL`).
 */
export function getAptitudeApiBaseUrl(): string {
  const raw =
    process.env.NEXT_PUBLIC_APTITUDE_API_URL || DEFAULT_APTITUDE_API_URL;
  return raw.replace(/\/+$/, "");
}

/**
 * Resolves the Compiler & Sandbox microservice base URL (`NEXT_PUBLIC_COMPILER_API_URL`).
 */
export function getCompilerApiBaseUrl(): string {
  const raw =
    process.env.NEXT_PUBLIC_COMPILER_API_URL || DEFAULT_COMPILER_API_URL;
  return raw.replace(/\/+$/, "");
}

/**
 * Resolves the Analytics & Placement Workflows microservice base URL (`NEXT_PUBLIC_ANALYTICS_API_URL`).
 */
export function getAnalyticsApiBaseUrl(): string {
  const raw =
    process.env.NEXT_PUBLIC_ANALYTICS_API_URL || DEFAULT_ANALYTICS_API_URL;
  return raw.replace(/\/+$/, "");
}

function isPlainJsonBody(body: unknown): boolean {
  if (body === null || body === undefined) {
    return false;
  }
  if (
    typeof body === "string" ||
    body instanceof FormData ||
    body instanceof URLSearchParams ||
    body instanceof Blob ||
    body instanceof ArrayBuffer ||
    ArrayBuffer.isView(body)
  ) {
    return false;
  }
  return typeof body === "object";
}

function extractFieldErrors(value: unknown): Record<string, string> | undefined {
  if (value === null || typeof value !== "object" || Array.isArray(value)) {
    return undefined;
  }
  const result: Record<string, string> = {};
  for (const [key, entry] of Object.entries(value)) {
    if (typeof entry === "string") {
      result[key] = entry;
    }
  }
  return Object.keys(result).length > 0 ? result : undefined;
}

/**
 * Parses an HTTP error response (RFC 7807 ProblemDetail or fallback) into an ApiError.
 */
export async function parseApiError(response: Response): Promise<ApiError> {
  const fallbackMessage = response.statusText || "Request failed.";

  try {
    const rawText = await response.text();
    if (!rawText) {
      return new ApiError(
        { status: response.status, detail: fallbackMessage },
        response.status,
        fallbackMessage
      );
    }

    const parsed: unknown = JSON.parse(rawText);
    if (parsed !== null && typeof parsed === "object" && !Array.isArray(parsed)) {
      const record = parsed as Record<string, unknown>;
      const problem: ProblemDetail = {
        type: typeof record.type === "string" ? record.type : undefined,
        title: typeof record.title === "string" ? record.title : undefined,
        status:
          typeof record.status === "number" ? record.status : response.status,
        detail: typeof record.detail === "string" ? record.detail : undefined,
        instance:
          typeof record.instance === "string" ? record.instance : undefined,
        timestamp:
          typeof record.timestamp === "string" ? record.timestamp : undefined,
        errorCode:
          typeof record.errorCode === "string" ? record.errorCode : undefined,
        fieldErrors: extractFieldErrors(record.fieldErrors),
      };
      return new ApiError(problem, response.status, fallbackMessage);
    }
  } catch {
    // Non-JSON error response falls through to generic ApiError.
  }

  return new ApiError(
    { status: response.status, detail: fallbackMessage },
    response.status,
    fallbackMessage
  );
}

/**
 * Executes a single-flight session refresh against the same-origin Next.js BFF.
 * Concurrent callers share one in-flight request to avoid triggering server-side
 * refresh-token reuse detection. Throws `ApiError` on failure so callers can
 * distinguish 401/403 session rejections from transient 5xx/network errors.
 */
export async function refreshSessionSingleFlight(): Promise<SessionAuthResponse> {
  if (refreshPromise) {
    return refreshPromise;
  }

  const tokenAtStart = accessToken;

  refreshPromise = (async (): Promise<SessionAuthResponse> => {
    try {
      let response: Response;
      try {
        response = await fetch("/api/auth/refresh", {
          method: "POST",
          credentials: "same-origin",
          headers: {
            Accept: "application/json, application/problem+json",
          },
          cache: "no-store",
        });
      } catch {
        throw new ApiError(
          {
            status: 0,
            title: "Network Error",
            detail: "Unable to reach the authentication service.",
            errorCode: "NETWORK_ERROR",
          },
          0
        );
      }

      if (!response.ok) {
        const apiError = await parseApiError(response);
        if (
          (apiError.status === 401 || apiError.status === 403) &&
          accessToken === tokenAtStart
        ) {
          clearAccessToken();
        }
        throw apiError;
      }

      let rawSession: unknown;
      try {
        rawSession = await response.json();
      } catch {
        throw new ApiError(
          {
            status: 502,
            title: "Bad Gateway",
            detail: "Authentication service returned an invalid session payload.",
            errorCode: "INVALID_UPSTREAM_RESPONSE",
          },
          502
        );
      }

      if (
        rawSession === null ||
        typeof rawSession !== "object" ||
        Array.isArray(rawSession) ||
        typeof (rawSession as Record<string, unknown>).accessToken !== "string" ||
        ((rawSession as Record<string, unknown>).accessToken as string).trim()
          .length === 0
      ) {
        throw new ApiError(
          {
            status: 502,
            title: "Bad Gateway",
            detail: "Authentication service returned an invalid session payload.",
            errorCode: "INVALID_UPSTREAM_RESPONSE",
          },
          502
        );
      }

      const session = rawSession as SessionAuthResponse;
      setAccessToken(session.accessToken);
      return session;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

function buildRequestInit(
  options: ApiRequestOptions,
  token: string | null
): RequestInit {
  const { body, headers: rawHeaders, skipAuthRetry, baseUrl, ...rest } = options;
  void skipAuthRetry;
  void baseUrl;

  const headers = new Headers(rawHeaders);
  if (!headers.has("Accept")) {
    headers.set("Accept", "application/json, application/problem+json");
  }

  if (token && !headers.has("Authorization")) {
    headers.set("Authorization", `Bearer ${token}`);
  }

  let serializedBody: BodyInit | undefined;
  if (body !== undefined && body !== null) {
    if (isPlainJsonBody(body)) {
      if (!headers.has("Content-Type")) {
        headers.set("Content-Type", "application/json");
      }
      serializedBody = JSON.stringify(body);
    } else {
      serializedBody = body as BodyInit;
    }
  }

  return {
    ...rest,
    headers,
    ...(serializedBody !== undefined ? { body: serializedBody } : {}),
  };
}

function resolveTargetUrl(path: string, baseUrl?: string): string {
  if (/^https?:\/\//i.test(path)) {
    return path;
  }
  const rawBase = baseUrl !== undefined ? baseUrl : getApiBaseUrl();
  const normalizedBase = rawBase.replace(/\/+$/, "");
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  return `${normalizedBase}${normalizedPath}`;
}

function shouldAttachBearerToken(resolvedUrl: string): boolean {
  const fallbackOrigin =
    typeof window !== "undefined" ? window.location.origin : "http://localhost";

  try {
    const targetUrl = new URL(resolvedUrl, fallbackOrigin);
    if (targetUrl.protocol !== "http:" && targetUrl.protocol !== "https:") {
      return false;
    }

    const apiOrigin = new URL(getApiBaseUrl(), fallbackOrigin).origin;
    const aptitudeOrigin = new URL(
      getAptitudeApiBaseUrl(),
      fallbackOrigin
    ).origin;
    const compilerOrigin = new URL(
      getCompilerApiBaseUrl(),
      fallbackOrigin
    ).origin;
    const analyticsOrigin = new URL(
      getAnalyticsApiBaseUrl(),
      fallbackOrigin
    ).origin;
    if (
      targetUrl.origin === apiOrigin ||
      targetUrl.origin === aptitudeOrigin ||
      targetUrl.origin === compilerOrigin ||
      targetUrl.origin === analyticsOrigin
    ) {
      return true;
    }

    if (
      resolvedUrl.startsWith("/") &&
      !resolvedUrl.startsWith("//") &&
      !resolvedUrl.startsWith("/\\") &&
      targetUrl.origin === fallbackOrigin
    ) {
      return true;
    }

    if (
      typeof window !== "undefined" &&
      targetUrl.origin === window.location.origin
    ) {
      return true;
    }

    return false;
  } catch {
    return false;
  }
}

async function executeFetch(
  url: string,
  options: ApiRequestOptions,
  token: string | null
): Promise<Response> {
  const scopedToken = shouldAttachBearerToken(url) ? token : null;
  try {
    return await fetch(url, buildRequestInit(options, scopedToken));
  } catch {
    throw new ApiError(
      {
        status: 0,
        title: "Network Error",
        detail: "Unable to reach the server. Please check your connection.",
        errorCode: "NETWORK_ERROR",
      },
      0
    );
  }
}

async function parseSuccessResponse<T>(response: Response): Promise<T> {
  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) {
    return undefined as T;
  }

  return JSON.parse(text) as T;
}

/**
 * Typed HTTP client targeting Spring Boot (`NEXT_PUBLIC_API_URL`) with automatic
 * Bearer injection, RFC 7807 ProblemDetail parsing, and single-flight 401 refresh retry.
 */
export const apiClient = {
  async request<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
    const url = resolveTargetUrl(path, options.baseUrl);
    const canAttachAuth = shouldAttachBearerToken(url);
    const sentToken = canAttachAuth ? getAccessToken() : null;

    let response = await executeFetch(url, options, sentToken);

    if (response.status === 401 && canAttachAuth && !options.skipAuthRetry) {
      const latestToken = getAccessToken();
      let retryToken: string | null = null;

      if (latestToken && latestToken !== sentToken) {
        retryToken = latestToken;
      } else {
        try {
          const refreshed = await refreshSessionSingleFlight();
          retryToken = refreshed.accessToken;
        } catch (error) {
          if (
            error instanceof ApiError &&
            (error.status === 401 || error.status === 403)
          ) {
            unauthorizedHandler?.();
            throw await parseApiError(response);
          }
          throw error;
        }
      }

      response = await executeFetch(url, options, retryToken);
    }

    if (!response.ok) {
      throw await parseApiError(response);
    }

    return parseSuccessResponse<T>(response);
  },

  get<T>(
    path: string,
    options?: Omit<ApiRequestOptions, "method" | "body">
  ): Promise<T> {
    return apiClient.request<T>(path, { ...options, method: "GET" });
  },

  post<T>(
    path: string,
    body?: unknown,
    options?: Omit<ApiRequestOptions, "method" | "body">
  ): Promise<T> {
    return apiClient.request<T>(path, { ...options, method: "POST", body });
  },

  put<T>(
    path: string,
    body?: unknown,
    options?: Omit<ApiRequestOptions, "method" | "body">
  ): Promise<T> {
    return apiClient.request<T>(path, { ...options, method: "PUT", body });
  },

  patch<T>(
    path: string,
    body?: unknown,
    options?: Omit<ApiRequestOptions, "method" | "body">
  ): Promise<T> {
    return apiClient.request<T>(path, { ...options, method: "PATCH", body });
  },

  delete<T>(
    path: string,
    options?: Omit<ApiRequestOptions, "method" | "body">
  ): Promise<T> {
    return apiClient.request<T>(path, { ...options, method: "DELETE" });
  },

  async downloadBlob(
    path: string,
    options: Omit<ApiRequestOptions, "method" | "body"> = {}
  ): Promise<{ blob: Blob; filename: string | null }> {
    const url = resolveTargetUrl(path, options.baseUrl);
    const canAttachAuth = shouldAttachBearerToken(url);
    const sentToken = canAttachAuth ? getAccessToken() : null;
    const requestOptions: ApiRequestOptions = {
      ...options,
      method: "GET",
      headers: {
        Accept: "text/csv, application/problem+json",
        ...(options.headers ?? {}),
      },
    };

    let response = await executeFetch(url, requestOptions, sentToken);

    if (response.status === 401 && canAttachAuth && !options.skipAuthRetry) {
      const latestToken = getAccessToken();
      let retryToken: string | null = null;

      if (latestToken && latestToken !== sentToken) {
        retryToken = latestToken;
      } else {
        try {
          const refreshed = await refreshSessionSingleFlight();
          retryToken = refreshed.accessToken;
        } catch (error) {
          if (
            error instanceof ApiError &&
            (error.status === 401 || error.status === 403)
          ) {
            unauthorizedHandler?.();
            throw await parseApiError(response);
          }
          throw error;
        }
      }

      response = await executeFetch(url, requestOptions, retryToken);
    }

    if (!response.ok) {
      throw await parseApiError(response);
    }

    const disposition = response.headers.get("Content-Disposition") ?? "";
    const match = /filename="?([^";]+)"?/i.exec(disposition);
    const blob = await response.blob();
    return {
      blob,
      filename: match ? match[1] : null,
    };
  },
};
