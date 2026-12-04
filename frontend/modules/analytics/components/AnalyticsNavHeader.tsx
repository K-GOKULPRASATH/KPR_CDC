"use client";

import Link from "next/link";
import type { Role } from "@/modules/auth/types/auth.types";

const STAFF_NAV = [
  { href: "/analytics", label: "Overview" },
  { href: "/analytics/cohorts", label: "Cohorts" },
  { href: "/analytics/drives", label: "Placement Drives" },
  { href: "/analytics/reports", label: "Configs & Reports" },
] as const;

export function AnalyticsNavHeader({
  title,
  subtitle,
  activeHref,
  role,
}: {
  title: string;
  subtitle: string;
  activeHref: string;
  role?: Role;
}) {
  const isStaffOrAdmin = role === "STAFF" || role === "ADMIN";

  return (
    <header className="space-y-4 border-b border-brand-navy-20 pb-5">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
        <div>
          <p className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-deep-teal">
            KPRIET Coimbatore • Placement Readiness &amp; Analytics
          </p>
          <h1 className="mt-1 font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
            {title}
          </h1>
          <p className="mt-1 text-sm text-brand-slate">{subtitle}</p>
        </div>

        <div className="print:hidden flex flex-wrap items-center gap-2.5">
          <button
            type="button"
            onClick={() => window.print()}
            className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-xs font-medium text-brand-navy hover:bg-brand-mist focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
          >
            Print / Save PDF
          </button>
          <Link
            href="/dashboard"
            className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-xs font-medium text-brand-navy hover:bg-brand-mist focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
          >
            Back to Dashboard
          </Link>
        </div>
      </div>

      {isStaffOrAdmin ? (
        <nav
          aria-label="Analytics sections"
          className="print:hidden flex flex-wrap gap-2"
        >
          {STAFF_NAV.map((item) => {
            const active = activeHref === item.href;
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`rounded-md px-3 py-1.5 text-sm font-medium transition-colors ${
                  active
                    ? "bg-brand-navy text-brand-white"
                    : "border border-brand-navy-20 bg-brand-white text-brand-navy hover:bg-brand-mist"
                }`}
              >
                {item.label}
              </Link>
            );
          })}
        </nav>
      ) : null}
    </header>
  );
}
