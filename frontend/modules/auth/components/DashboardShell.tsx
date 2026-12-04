"use client";

import { useState } from "react";
import Link from "next/link";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { Role } from "@/modules/auth/types/auth.types";
import { RoleGuard } from "@/modules/auth/components/RoleGuard";
import { AdminAccessPanel } from "@/modules/auth/components/AdminAccessPanel";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { SessionUnavailableCard } from "@/modules/auth/components/SessionUnavailableCard";
import {
  DESIGNATION_LABELS,
  describeUserScope,
} from "@/modules/auth/utils/kprietEmailPolicy";

interface DashboardSectionItem {
  title: string;
  summary: string;
  status: string;
  href?: string;
}

const ROLE_DISPLAY_NAMES: Record<Role, string> = {
  STUDENT: "Student Workspace",
  STAFF: "Staff & Faculty Workspace",
  ADMIN: "Platform Administration",
};

const ROLE_SECTIONS: Record<Role, readonly DashboardSectionItem[]> = {
  STUDENT: [
    {
      title: "Upcoming Aptitude Tests",
      summary:
        "View scheduled quantitative, logical, and verbal assessments assigned to your cohort.",
      status: "Open Aptitude Hub",
      href: "/aptitude",
    },
    {
      title: "Coding Practice Compiler",
      summary:
        "Solve curated data structures and algorithmic challenges with automated test execution.",
      status: "Open Coding Lab",
      href: "/compiler",
    },
    {
      title: "Placement Readiness",
      summary:
        "Track completion milestones, mock interview scores, and eligibility benchmarks.",
      status: "Open Readiness Hub",
      href: "/analytics",
    },
  ],
  STAFF: [
    {
      title: "Cohort Management",
      summary:
        "Organize department batches, mentor groups, and placement drive participation.",
      status: "Open Cohort Tests",
      href: "/aptitude/manage",
    },
    {
      title: "Assessment Authoring",
      summary:
        "Create aptitude question banks, configure timed rounds, and review proctoring reports.",
      status: "Open Aptitude Console",
      href: "/aptitude/manage",
    },
    {
      title: "Coding Problem Authoring",
      summary:
        "Author coding problems, sample and hidden test suites, and inspect sandboxed submissions.",
      status: "Open Compiler Console",
      href: "/compiler/manage",
    },
    {
      title: "Student Reports",
      summary:
        "Review department-level test performance, coding submissions, and readiness trends.",
      status: "Open Analytics Console",
      href: "/analytics",
    },
  ],
  ADMIN: [
    {
      title: "Platform Users",
      summary:
        "Inspect active student, staff, and internal administrator accounts across departments.",
      status: "Core Auth Active",
    },
    {
      title: "Role Governance",
      summary:
        "Manage elevated access policies, account suspensions, and audit trail visibility.",
      status: "Policy Enforced",
    },
    {
      title: "Service Health",
      summary:
        "Monitor Core Auth, Aptitude Engine, and AISDOP Compiler availability and latency.",
      status: "Actuator Connected",
    },
    {
      title: "Placement Analytics",
      summary:
        "Govern institutional readiness weights, cross-service syncs, cohorts, and drive exports.",
      status: "Open Analytics Console",
      href: "/analytics",
    },
  ],
};

function formatTimestamp(isoDate: string): string {
  const parsed = new Date(isoDate);
  if (Number.isNaN(parsed.getTime())) {
    return isoDate;
  }
  return parsed.toLocaleDateString(undefined, {
    year: "numeric",
    month: "short",
    day: "numeric",
  });
}

function DashboardSectionGrid({
  role,
  items,
}: {
  role: Role;
  items: readonly DashboardSectionItem[];
}) {
  return (
    <section aria-labelledby={`section-heading-${role.toLowerCase()}`}>
      <div className="mb-4 flex items-center justify-between">
        <h2
          id={`section-heading-${role.toLowerCase()}`}
          className="text-base font-semibold text-slate-900"
        >
          {ROLE_DISPLAY_NAMES[role]}
        </h2>
        <span className="rounded-full border border-slate-200 bg-white px-2.5 py-0.5 text-xs font-medium text-slate-600">
          Role: {role}
        </span>
      </div>
      <div className="grid gap-4 sm:grid-cols-3">
        {items.map((item) => (
          <article
            key={item.title}
            className="flex flex-col justify-between rounded-lg border border-slate-200 bg-white p-5 shadow-xs"
          >
            <div>
              <h3 className="text-sm font-semibold text-slate-900">
                {item.title}
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-slate-600">
                {item.summary}
              </p>
            </div>
            {item.href ? (
              <Link
                href={item.href}
                className="mt-4 inline-flex w-fit items-center rounded bg-slate-900 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-800"
              >
                {item.status}
              </Link>
            ) : (
              <p className="mt-4 inline-flex w-fit items-center rounded bg-zinc-100 px-2 py-0.5 text-xs font-medium text-zinc-700">
                {item.status}
              </p>
            )}
          </article>
        ))}
      </div>
    </section>
  );
}

/**
 * Authenticated, role-aware dashboard shell displaying user profile metadata,
 * live `/api/v1/auth/me` verification, logout, and role-gated workspace cards.
 */
export function DashboardShell() {
  const {
    user,
    isLoading,
    isAuthenticated,
    sessionError,
    logout,
    refreshProfile,
    retrySession,
  } = useAuth();
  const [isVerifying, setIsVerifying] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);
  const [verifyNotice, setVerifyNotice] = useState<{
    ok: boolean;
    message: string;
  } | null>(null);

  async function handleVerifySession() {
    if (isVerifying) {
      return;
    }
    setIsVerifying(true);
    setVerifyNotice(null);

    try {
      const refreshedUser = await refreshProfile();
      if (refreshedUser) {
        const checkedAt = new Date().toLocaleTimeString();
        setVerifyNotice({
          ok: true,
          message: `Session verified via /api/v1/auth/me at ${checkedAt} (${refreshedUser.email}).`,
        });
      } else {
        setVerifyNotice({
          ok: false,
          message:
            "Session verification failed. Your token may have expired or been revoked.",
        });
      }
    } finally {
      setIsVerifying(false);
    }
  }

  async function handleLogout() {
    if (isLoggingOut) {
      return;
    }
    setIsLoggingOut(true);
    try {
      await logout();
    } finally {
      setIsLoggingOut(false);
    }
  }

  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <div
          role="status"
          aria-live="polite"
          className="mx-auto flex max-w-5xl items-center gap-3 rounded-lg border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs"
        >
          <SpinnerIcon />
          <span>Loading your KPR-PIP workspace...</span>
        </div>
      </div>
    );
  }

  if (!user && sessionError) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-16">
        <SessionUnavailableCard
          message={sessionError}
          onRetry={retrySession}
          onLogout={logout}
          headingAs="h1"
          className="mx-auto max-w-md text-center"
        />
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-16">
        <div className="mx-auto max-w-md rounded-xl border border-slate-200 bg-white p-6 text-center shadow-xs">
          <h1 className="text-lg font-semibold text-slate-900">
            Session required
          </h1>
          <p className="mt-2 text-sm text-slate-600">
            Sign in with your KPR-PIP credentials to access the dashboard.
          </p>
          <div className="mt-5 flex justify-center gap-3">
            <Link
              href="/login"
              className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500"
            >
              Sign in
            </Link>
            <Link
              href="/"
              className="rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500"
            >
              Home
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <div className="flex items-center gap-3">
            <Link
              href="/"
              className="text-base font-semibold tracking-tight text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 rounded"
            >
              KPR-PIP
            </Link>
            <span aria-hidden="true" className="text-slate-300">
              /
            </span>
            <span className="text-sm font-medium text-slate-600">
              Dashboard
            </span>
          </div>

          <div className="flex items-center gap-2.5">
            <button
              type="button"
              onClick={handleVerifySession}
              disabled={isVerifying || isLoggingOut}
              aria-busy={isVerifying}
              className="inline-flex items-center gap-2 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-700 shadow-xs transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isVerifying ? (
                <>
                  <SpinnerIcon />
                  <span>Verifying...</span>
                </>
              ) : (
                <span>Verify Session (/me)</span>
              )}
            </button>

            <button
              type="button"
              onClick={handleLogout}
              disabled={isLoggingOut}
              aria-busy={isLoggingOut}
              className="inline-flex items-center gap-2 rounded-md bg-slate-900 px-3.5 py-1.5 text-sm font-medium text-white shadow-xs transition-colors hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isLoggingOut ? (
                <>
                  <SpinnerIcon />
                  <span>Signing out...</span>
                </>
              ) : (
                <span>Sign out</span>
              )}
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-5xl flex-1 space-y-8 px-6 py-8">
        {verifyNotice && (
          <div
            role={verifyNotice.ok ? "status" : "alert"}
            aria-live="polite"
            className={
              verifyNotice.ok
                ? "rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-900"
                : "rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
            }
          >
            {verifyNotice.message}
          </div>
        )}

        <section
          aria-labelledby="profile-card-heading"
          className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs"
        >
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
            <div>
              <div className="flex flex-wrap items-center gap-2.5">
                <h1
                  id="profile-card-heading"
                  className="text-xl font-semibold tracking-tight text-slate-900"
                >
                  {user.name}
                </h1>
                <span className="inline-flex items-center rounded-full border border-slate-200 bg-slate-100 px-2.5 py-0.5 text-xs font-semibold tracking-wide text-slate-800">
                  {user.role}
                </span>
                {user.designation && (
                  <span className="inline-flex items-center rounded-full border border-slate-200 bg-white px-2.5 py-0.5 text-xs font-medium text-slate-700">
                    {DESIGNATION_LABELS[user.designation] ?? user.designation}
                  </span>
                )}
              </div>
              <p className="mt-1 text-sm text-slate-600">{user.email}</p>
              <p className="mt-1 text-xs font-medium text-slate-500">
                Access Scope:{" "}
                {describeUserScope(
                  user.designation,
                  user.department,
                  user.passingYear
                )}
              </p>
            </div>

            <dl className="grid grid-cols-2 gap-x-6 gap-y-2 text-sm sm:grid-cols-3 sm:text-right">
              <div>
                <dt className="text-xs font-medium uppercase tracking-wider text-slate-500">
                  Department
                </dt>
                <dd className="mt-0.5 font-medium text-slate-900">
                  {user.department}
                </dd>
              </div>
              {user.passingYear !== null && (
                <div>
                  <dt className="text-xs font-medium uppercase tracking-wider text-slate-500">
                    Passing Year
                  </dt>
                  <dd className="mt-0.5 font-medium text-slate-900">
                    {user.passingYear}
                  </dd>
                </div>
              )}
              <div>
                <dt className="text-xs font-medium uppercase tracking-wider text-slate-500">
                  Member since
                </dt>
                <dd className="mt-0.5 font-medium text-slate-900">
                  {formatTimestamp(user.createdAt)}
                </dd>
              </div>
            </dl>
          </div>
        </section>

        {(["STUDENT", "STAFF", "ADMIN"] as const).map((role) => (
          <RoleGuard key={role} allowedRoles={[role]} fallback={null}>
            <DashboardSectionGrid role={role} items={ROLE_SECTIONS[role]} />
          </RoleGuard>
        ))}

        <RoleGuard allowedRoles={["ADMIN"]} fallback={null}>
          <AdminAccessPanel currentUserId={user.id} />
        </RoleGuard>
      </main>
    </div>
  );
}
