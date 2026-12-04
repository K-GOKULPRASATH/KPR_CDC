export const SESSION_COOKIE_NAME = "kpr_refresh_token";

export const PROTECTED_PREFIXES = [
  "/dashboard",
  "/aptitude",
  "/compiler",
  "/analytics",
] as const;

export const AUTH_GUEST_ROUTES = ["/login", "/register"] as const;

export const DEFAULT_AUTHENTICATED_REDIRECT = "/dashboard";

function matchesPrefix(pathname: string, prefixes: readonly string[]): boolean {
  return prefixes.some(
    (prefix) => pathname === prefix || pathname.startsWith(`${prefix}/`)
  );
}

/**
 * Returns true when the pathname belongs to a protected application route.
 */
export function isProtectedPath(pathname: string): boolean {
  return matchesPrefix(pathname, PROTECTED_PREFIXES);
}

/**
 * Returns true when the pathname is a guest-only authentication route.
 */
export function isGuestAuthPath(pathname: string): boolean {
  return matchesPrefix(pathname, AUTH_GUEST_ROUTES);
}

/**
 * Validates a redirect target so only safe, relative same-origin paths are accepted.
 * Rejects protocol-relative URLs (e.g. //evil.com), external origins, backslashes,
 * control characters, and guest-auth loop targets, falling back to /dashboard.
 */
export function sanitizeRedirectPath(target: string | null): string {
  if (!target) {
    return DEFAULT_AUTHENTICATED_REDIRECT;
  }

  const trimmed = target.trim();

  if (
    !trimmed.startsWith("/") ||
    trimmed.startsWith("//") ||
    trimmed.startsWith("/\\") ||
    trimmed.includes("\\") ||
    /[\x00-\x1f\x7f]/.test(trimmed)
  ) {
    return DEFAULT_AUTHENTICATED_REDIRECT;
  }

  try {
    const parsed = new URL(trimmed, "http://localhost");
    if (
      parsed.origin !== "http://localhost" ||
      !parsed.pathname.startsWith("/") ||
      parsed.pathname.startsWith("//") ||
      isGuestAuthPath(parsed.pathname)
    ) {
      return DEFAULT_AUTHENTICATED_REDIRECT;
    }
    return `${parsed.pathname}${parsed.search}${parsed.hash}`;
  } catch {
    return DEFAULT_AUTHENTICATED_REDIRECT;
  }
}
