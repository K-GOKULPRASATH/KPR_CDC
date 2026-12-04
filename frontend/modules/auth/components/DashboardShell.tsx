"use client";

import { useState } from "react";
import Link from "next/link";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { Role } from "@/modules/auth/types/auth.types";
import { RoleGuard } from "@/modules/auth/components/RoleGuard";
import { AdminAccessPanel } from "@/modules/auth/components/AdminAccessPanel";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { SessionUnavailableCard } from "@/modules/auth/components/SessionUnavailableCard";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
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
          className="font-display text-lg font-bold tracking-[-0.01em] text-brand-navy"
        >
          {ROLE_DISPLAY_NAMES[role]}
        </h2>
        <span className="rounded-full border border-brand-navy-20 bg-brand-deep-teal-15 px-2.5 py-0.5 text-xs font-semibold text-brand-navy">
          Role: {role}
        </span>
      </div>
      <div className="grid gap-4 sm:grid-cols-3">
        {items.map((item) => (
          <article
            key={item.title}
            className="flex flex-col justify-between rounded-lg border border-brand-navy-20 border-t-2 border-t-brand-navy bg-brand-white p-5 shadow-xs"
          >
            <div>
              <h3 className="font-display text-base font-bold text-brand-navy">
                {item.title}
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-brand-slate">
                {item.summary}
              </p>
            </div>
            {item.href ? (
              <Link
                href={item.href}
                className="mt-4 inline-flex w-fit items-center rounded-md bg-brand-deep-teal px-3 py-1.5 text-xs font-medium text-brand-white transition-colors hover:bg-brand-navy focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
              >
                {item.status}
              </Link>
            ) : (
              <p className="mt-4 inline-flex w-fit items-center rounded border border-brand-navy-20 bg-brand-mist px-2.5 py-0.5 text-xs font-medium text-brand-navy">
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
      <div className="min-h-screen bg-brand-mist px-6 py-12">
        <div
          role="status"
          aria-live="polite"
          className="mx-auto flex max-w-5xl items-center gap-3 rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs"
        >
          <SpinnerIcon />
          <span>Loading your KPR-PIP workspace...</span>
        </div>
      </div>
    );
  }

  if (!user && sessionError) {
    return (
      <div className="min-h-screen bg-brand-mist px-6 py-16">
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
      <div className="min-h-screen bg-brand-mist px-6 py-16">
        <div className="mx-auto max-w-md rounded-xl border border-brand-navy-20 border-t-4 border-t-brand-navy bg-brand-white p-6 text-center shadow-xs">
          <h1 className="font-display text-lg font-bold text-brand-navy">
            Session required
          </h1>
          <p className="mt-2 text-sm text-brand-slate">
            Sign in with your KPR-PIP credentials to access the dashboard.
          </p>
          <div className="mt-5 flex justify-center gap-3">
            <Link
              href="/login"
              className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
            >
              Sign in
            </Link>
            <Link
              href="/"
              className="rounded-md border border-brand-navy-20 bg-brand-white px-4 py-2 text-sm font-medium text-brand-navy hover:bg-brand-mist focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
            >
              Home
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Dashboard" maxWidthClass="max-w-5xl">
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={handleVerifySession}
            disabled={isVerifying || isLoggingOut}
            aria-busy={isVerifying}
            className="inline-flex items-center gap-2 rounded-md border border-brand-foil-silver/60 bg-transparent px-3 py-1.5 text-sm font-medium text-brand-white transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold disabled:cursor-not-allowed disabled:opacity-60"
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
            className="inline-flex items-center gap-2 rounded-md bg-brand-deep-teal px-3.5 py-1.5 text-sm font-medium text-brand-white transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold disabled:cursor-not-allowed disabled:opacity-60"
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
      </BrandHeader>

      <main className="mx-auto w-full max-w-5xl flex-1 space-y-8 px-6 py-8">
        {verifyNotice && (
          <div
            role={verifyNotice.ok ? "status" : "alert"}
            aria-live="polite"
            className={
              verifyNotice.ok
                ? "rounded-lg border border-brand-mint bg-brand-mint-30 px-4 py-3 text-sm font-medium text-brand-navy"
                : "rounded-lg border border-brand-maroon/40 bg-brand-maroon-15 px-4 py-3 text-sm font-medium text-brand-navy"
            }
          >
            {verifyNotice.message}
          </div>
        )}

        <section
          aria-labelledby="profile-card-heading"
          className="rounded-xl border border-brand-navy-20 border-l-4 border-l-brand-navy bg-brand-white p-6 shadow-xs"
        >
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-start">
            <div>
              <div className="flex flex-wrap items-center gap-2.5">
                <h1
                  id="profile-card-heading"
                  className="font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy"
                >
                  {user.name}
                </h1>
                <span className="inline-flex items-center rounded-full border border-brand-deep-teal/30 bg-brand-deep-teal-15 px-2.5 py-0.5 text-xs font-semibold tracking-wide text-brand-navy">
                  {user.role}
                </span>
                {user.designation && (
                  <span className="inline-flex items-center rounded-full border border-brand-sage-teal/40 bg-brand-sage-teal-30 px-2.5 py-0.5 text-xs font-medium text-brand-navy">
                    {DESIGNATION_LABELS[user.designation] ?? user.designation}
                  </span>
                )}
              </div>
              <p className="mt-1 text-sm text-brand-slate">{user.email}</p>
              <p className="mt-1 text-xs font-medium text-brand-slate">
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
                <dt className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                  Department
                </dt>
                <dd className="mt-0.5 font-medium text-brand-navy">
                  {user.department}
                </dd>
              </div>
              {user.passingYear !== null && (
                <div>
                  <dt className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                    Passing Year
                  </dt>
                  <dd className="mt-0.5 font-medium text-brand-navy">
                    {user.passingYear}
                  </dd>
                </div>
              )}
              <div>
                <dt className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                  Member since
                </dt>
                <dd className="mt-0.5 font-medium text-brand-navy">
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

      <BrandFooter maxWidthClass="max-w-5xl" />
    </div>
  );
}
