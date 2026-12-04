"use client";

import Link from "next/link";
import type { AttemptResultResponse } from "@/modules/aptitude/types/aptitude.types";

interface AttemptResultViewProps {
  result: AttemptResultResponse;
}

export function AttemptResultView({ result }: AttemptResultViewProps) {
  const statusLabel =
    result.status === "ELIMINATED"
      ? "Eliminated (Proctoring)"
      : result.status === "TIMED_OUT"
        ? "Auto-Submitted (Timeout)"
        : "Submitted";

  return (
    <div className="mx-auto max-w-2xl rounded-xl border border-brand-navy-20 border-t-4 border-t-brand-navy bg-brand-white p-6 shadow-xs">
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-brand-navy-10 pb-4">
        <div>
          <h1 className="font-display text-xl font-bold tracking-[-0.01em] text-brand-navy">
            {result.testTitle}
          </h1>
          <p className="mt-1 text-xs text-brand-slate">Status: {statusLabel}</p>
        </div>
        <span
          className={
            result.passed
              ? "rounded-full border border-brand-mint bg-brand-mint-30 px-3 py-1 text-xs font-semibold text-brand-navy"
              : "rounded-full border border-brand-maroon/40 bg-brand-maroon-15 px-3 py-1 text-xs font-semibold text-brand-navy"
          }
        >
          {result.passed ? "PASSED" : "NOT PASSED"}
        </span>
      </div>

      <dl className="mt-5 grid grid-cols-2 gap-4 sm:grid-cols-3">
        <div className="rounded-lg border border-brand-navy-10 bg-brand-mist p-3">
          <dt className="text-xs text-brand-slate">Score</dt>
          <dd className="mt-1 text-base font-semibold text-brand-navy">
            {result.rawScore} / {result.maxScore}
          </dd>
        </div>
        <div className="rounded-lg border border-brand-navy-10 bg-brand-mist p-3">
          <dt className="text-xs text-brand-slate">Percentage</dt>
          <dd className="mt-1 text-base font-semibold text-brand-navy">
            {result.percentage}%
          </dd>
        </div>
        <div className="rounded-lg border border-brand-navy-10 bg-brand-mist p-3">
          <dt className="text-xs text-brand-slate">Strikes</dt>
          <dd className="mt-1 text-base font-semibold text-brand-navy">
            {result.strikeCount} / {result.maxStrikes}
          </dd>
        </div>
        <div className="rounded-lg border border-brand-navy-10 bg-brand-mist p-3">
          <dt className="text-xs text-brand-slate">Correct</dt>
          <dd className="mt-1 text-sm font-semibold text-brand-deep-teal">
            {result.correctCount}
          </dd>
        </div>
        <div className="rounded-lg border border-brand-navy-10 bg-brand-mist p-3">
          <dt className="text-xs text-brand-slate">Wrong</dt>
          <dd className="mt-1 text-sm font-semibold text-brand-maroon">
            {result.wrongCount}
          </dd>
        </div>
        <div className="rounded-lg border border-brand-navy-10 bg-brand-mist p-3">
          <dt className="text-xs text-brand-slate">Unanswered</dt>
          <dd className="mt-1 text-sm font-semibold text-brand-slate">
            {result.unansweredCount}
          </dd>
        </div>
      </dl>

      <div className="mt-6 flex items-center justify-between border-t border-brand-navy-10 pt-4">
        <Link
          href="/aptitude"
          className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
        >
          Back to Assessments
        </Link>
        <Link
          href="/dashboard"
          className="text-sm font-medium text-brand-deep-teal hover:underline"
        >
          Return to Dashboard
        </Link>
      </div>
    </div>
  );
}
