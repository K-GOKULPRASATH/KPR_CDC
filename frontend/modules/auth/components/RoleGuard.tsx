"use client";

import { useEffect, type ReactNode } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { Role } from "@/modules/auth/types/auth.types";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { SessionUnavailableCard } from "@/modules/auth/components/SessionUnavailableCard";

export interface RoleGuardProps {
  allowedRoles: readonly Role[];
  children: ReactNode;
  fallback?: ReactNode;
  redirectTo?: string;
}

/**
 * Client-side role gate rendering a loading indicator while session hydration
 * runs, redirecting unauthenticated users, and showing an accessible fallback
 * when the signed-in role is not permitted.
 */
export function RoleGuard({
  allowedRoles,
  children,
  fallback,
  redirectTo = "/login",
}: RoleGuardProps) {
  const router = useRouter();
  const {
    user,
    isLoading,
    isAuthenticated,
    sessionError,
    retrySession,
    logout,
  } = useAuth();

  useEffect(() => {
    if (!isLoading && !sessionError && (!isAuthenticated || !user)) {
      router.replace(redirectTo);
    }
  }, [isAuthenticated, isLoading, redirectTo, router, sessionError, user]);

  if (isLoading) {
    return (
      <div
        role="status"
        aria-live="polite"
        className="flex items-center justify-center gap-2.5 rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate"
      >
        <SpinnerIcon />
        <span>Verifying session permissions...</span>
      </div>
    );
  }

  if ((!isAuthenticated || !user) && sessionError) {
    return (
      <SessionUnavailableCard
        message={sessionError}
        onRetry={retrySession}
        onLogout={logout}
        headingAs="h2"
        className="text-center"
      />
    );
  }

  if (!isAuthenticated || !user) {
    return (
      <div
        role="status"
        aria-live="polite"
        className="rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate"
      >
        Redirecting to sign in...
      </div>
    );
  }

  if (!allowedRoles.includes(user.role)) {
    if (fallback !== undefined) {
      return <>{fallback}</>;
    }

    return (
      <section
        role="alert"
        aria-labelledby="role-guard-unauthorized-title"
        className="rounded-lg border border-brand-maroon/40 bg-brand-white p-6 shadow-xs"
      >
        <h2
          id="role-guard-unauthorized-title"
          className="font-display text-base font-bold text-brand-navy"
        >
          Access restricted
        </h2>
        <p className="mt-1.5 text-sm text-brand-slate">
          Your current role (
          <span className="font-medium text-brand-navy">{user.role}</span>) does
          not have permission to view this section. Required:{" "}
          <span className="font-medium text-brand-navy">
            {allowedRoles.join(", ")}
          </span>
          .
        </p>
        <div className="mt-4">
          <Link
            href="/dashboard"
            className="inline-flex items-center rounded-md border border-brand-navy-20 bg-brand-white px-3.5 py-2 text-sm font-medium text-brand-navy hover:bg-brand-mist focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
          >
            Return to dashboard
          </Link>
        </div>
      </section>
    );
  }

  return <>{children}</>;
}
