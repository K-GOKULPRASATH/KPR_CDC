import { sanitizeRedirectPath } from "@/lib/auth/routeConfig";
import { ApiError } from "@/modules/auth/types/auth.types";

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/**
 * Validates an email address against backend LoginRequest/RegisterRequest constraints.
 */
export function validateEmailField(email: string): string | undefined {
  const trimmed = email.trim();
  if (!trimmed) {
    return "Email is required";
  }
  if (!EMAIL_PATTERN.test(trimmed)) {
    return "Email must be a valid email address";
  }
  if (trimmed.length > 255) {
    return "Email must not exceed 255 characters";
  }
  return undefined;
}

/**
 * Resolves a safe post-authentication redirect path from an optional override
 * or the browser's `?redirect=` query parameter.
 */
export function resolveSafePostAuthRedirect(
  redirectOverride?: string | null
): string {
  if (redirectOverride !== undefined) {
    return sanitizeRedirectPath(redirectOverride);
  }
  if (typeof window !== "undefined") {
    const queryRedirect = new URLSearchParams(window.location.search).get(
      "redirect"
    );
    return sanitizeRedirectPath(queryRedirect);
  }
  return sanitizeRedirectPath(null);
}

/**
 * Maps an unknown caught error into form-level `errorMessage` and typed `fieldErrors`.
 */
export function extractFormErrors<TField extends string>(
  error: unknown,
  allowedFields: readonly TField[],
  fallbackMessage: string
): {
  errorMessage: string;
  fieldErrors: Partial<Record<TField, string>>;
} {
  if (error instanceof ApiError) {
    const fieldErrors: Partial<Record<TField, string>> = {};
    for (const field of allowedFields) {
      const message = error.fieldErrors[field];
      if (typeof message === "string" && message.length > 0) {
        fieldErrors[field] = message;
      }
    }
    return {
      errorMessage: error.detail || fallbackMessage,
      fieldErrors,
    };
  }

  return {
    errorMessage:
      error instanceof Error && error.message ? error.message : fallbackMessage,
    fieldErrors: {},
  };
}
