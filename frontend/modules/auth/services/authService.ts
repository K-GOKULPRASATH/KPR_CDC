import {
  apiClient,
  clearAccessToken,
  parseApiError,
  refreshSessionSingleFlight,
  setAccessToken,
} from "@/lib/apiClient";
import {
  ApiError,
  type LoginRequest,
  type RegisterRequest,
  type Role,
  type SessionAuthResponse,
  type UpdateUserAccessRequest,
  type UserResponse,
} from "@/modules/auth/types/auth.types";

async function postBffAuth(
  endpoint: "/api/auth/login" | "/api/auth/register",
  payload: LoginRequest | RegisterRequest
): Promise<SessionAuthResponse> {
  let response: Response;
  try {
    response = await fetch(endpoint, {
      method: "POST",
      credentials: "same-origin",
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json, application/problem+json",
      },
      body: JSON.stringify(payload),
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
    throw await parseApiError(response);
  }

  const session = (await response.json()) as SessionAuthResponse;
  setAccessToken(session.accessToken);
  return session;
}

/**
 * Authentication service bridging Next.js BFF cookie routes and Spring Boot REST endpoints.
 */
export const authService = {
  /**
   * Authenticates via Next.js BFF, setting the HttpOnly refresh cookie and storing
   * the short-lived access token in memory.
   */
  login(payload: LoginRequest): Promise<SessionAuthResponse> {
    return postBffAuth("/api/auth/login", payload);
  },

  /**
   * Registers a new user via Next.js BFF, setting the HttpOnly refresh cookie and
   * storing the short-lived access token in memory.
   */
  register(payload: RegisterRequest): Promise<SessionAuthResponse> {
    return postBffAuth("/api/auth/register", payload);
  },

  /**
   * Rotates the HttpOnly refresh cookie via the single-flight BFF refresh flow.
   * Returns null when no valid session exists (401/403); rethrows transient
   * upstream/network errors so callers do not confuse outages with logged-out state.
   */
  async refreshSession(): Promise<SessionAuthResponse | null> {
    try {
      return await refreshSessionSingleFlight();
    } catch (error) {
      if (
        error instanceof ApiError &&
        (error.status === 401 || error.status === 403)
      ) {
        return null;
      }
      throw error;
    }
  },

  /**
   * Revokes the current refresh session via Next.js BFF and always clears the
   * in-memory access token.
   */
  async logout(): Promise<void> {
    try {
      await fetch("/api/auth/logout", {
        method: "POST",
        credentials: "same-origin",
        cache: "no-store",
      });
    } finally {
      clearAccessToken();
    }
  },

  /**
   * Fetches the authenticated user profile directly from Spring Boot `/api/v1/auth/me`.
   */
  getMe(): Promise<UserResponse> {
    return apiClient.get<UserResponse>("/api/v1/auth/me");
  },

  /**
   * Lists user accounts for ADMIN access governance (`admin@kpriet.ac.in`).
   */
  listAdminUsers(filters?: {
    role?: Role;
    department?: string;
    passingYear?: number;
    active?: boolean;
    search?: string;
  }): Promise<UserResponse[]> {
    const params = new URLSearchParams();
    if (filters?.role) params.set("role", filters.role);
    if (filters?.department) params.set("department", filters.department);
    if (typeof filters?.passingYear === "number") {
      params.set("passingYear", String(filters.passingYear));
    }
    if (typeof filters?.active === "boolean") {
      params.set("active", String(filters.active));
    }
    if (filters?.search?.trim()) params.set("search", filters.search.trim());
    const query = params.toString();
    return apiClient.get<UserResponse[]>(
      `/api/v1/auth/admin/users${query ? `?${query}` : ""}`
    );
  },

  /**
   * Grants or revokes login access (and optional role/designation scope) for a user.
   */
  updateUserAccess(
    userId: string,
    payload: UpdateUserAccessRequest
  ): Promise<UserResponse> {
    return apiClient.patch<UserResponse>(
      `/api/v1/auth/admin/users/${encodeURIComponent(userId)}/access`,
      payload
    );
  },
};
