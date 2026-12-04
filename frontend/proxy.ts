import { NextResponse } from "next/server";
import type { NextRequest } from "next/server";
import {
  SESSION_COOKIE_NAME,
  isGuestAuthPath,
  isProtectedPath,
  sanitizeRedirectPath,
} from "./lib/auth/routeConfig";

/**
 * Next.js 16 request proxy guarding protected routes and guest auth routes
 * based on the presence of the first-party HttpOnly refresh session cookie.
 */
export function proxy(request: NextRequest): NextResponse {
  const { pathname, search } = request.nextUrl;
  const isAuthenticated = Boolean(
    request.cookies.get(SESSION_COOKIE_NAME)?.value
  );

  if (isProtectedPath(pathname) && !isAuthenticated) {
    const loginUrl = new URL("/login", request.url);
    loginUrl.searchParams.set("redirect", `${pathname}${search}`);
    return NextResponse.redirect(loginUrl);
  }

  if (isGuestAuthPath(pathname) && isAuthenticated) {
    const target = sanitizeRedirectPath(
      request.nextUrl.searchParams.get("redirect")
    );
    return NextResponse.redirect(new URL(target, request.url));
  }

  return NextResponse.next();
}

// Matcher entries must remain static string literals for Next.js build-time analysis.
export const config = {
  matcher: [
    "/dashboard/:path*",
    "/aptitude/:path*",
    "/compiler/:path*",
    "/analytics/:path*",
    "/login",
    "/register",
  ],
};
