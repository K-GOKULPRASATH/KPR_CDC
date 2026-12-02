import { cookies } from "next/headers";
import { SESSION_COOKIE_NAME } from "@/lib/auth/routeConfig";
import {
  buildProblemResponse,
  clearRefreshCookie,
  proxyAuthTokenEndpoint,
} from "../_backend";

export async function POST() {
  const cookieStore = await cookies();
  const refreshToken = cookieStore.get(SESSION_COOKIE_NAME)?.value;

  if (!refreshToken) {
    const response = buildProblemResponse(
      401,
      "UNAUTHORIZED",
      "Unauthorized",
      "No active refresh session cookie found.",
      "/api/auth/refresh"
    );
    clearRefreshCookie(response);
    return response;
  }

  return proxyAuthTokenEndpoint(
    "/api/v1/auth/refresh",
    { refreshToken },
    {
      instance: "/api/auth/refresh",
      clearCookieOnAuthFailure: true,
    }
  );
}
