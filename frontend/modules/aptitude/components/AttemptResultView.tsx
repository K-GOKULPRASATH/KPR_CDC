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
    <div className="mx-auto max-w-2xl rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
      <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-4">
        <div>
          <h1 className="text-lg font-semibold text-slate-900">
            {result.testTitle}
          </h1>
          <p className="mt-1 text-xs text-slate-500">Status: {statusLabel}</p>
        </div>
        <span
          className={
            result.passed
              ? "rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-800"
              : "rounded-full border border-red-200 bg-red-50 px-3 py-1 text-xs font-semibold text-red-800"
          }
        >
          {result.passed ? "PASSED" : "NOT PASSED"}
        </span>
      </div>

      <dl className="mt-5 grid grid-cols-2 gap-4 sm:grid-cols-3">
        <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
          <dt className="text-xs text-slate-500">Score</dt>
          <dd className="mt-1 text-base font-semibold text-slate-900">
            {result.rawScore} / {result.maxScore}
          </dd>
        </div>
        <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
          <dt className="text-xs text-slate-500">Percentage</dt>
          <dd className="mt-1 text-base font-semibold text-slate-900">
            {result.percentage}%
          </dd>
        </div>
        <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
          <dt className="text-xs text-slate-500">Strikes</dt>
          <dd className="mt-1 text-base font-semibold text-slate-900">
            {result.strikeCount} / {result.maxStrikes}
          </dd>
        </div>
        <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
          <dt className="text-xs text-slate-500">Correct</dt>
          <dd className="mt-1 text-sm font-semibold text-emerald-700">
            {result.correctCount}
          </dd>
        </div>
        <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
          <dt className="text-xs text-slate-500">Wrong</dt>
          <dd className="mt-1 text-sm font-semibold text-red-700">
            {result.wrongCount}
          </dd>
        </div>
        <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
          <dt className="text-xs text-slate-500">Unanswered</dt>
          <dd className="mt-1 text-sm font-semibold text-slate-700">
            {result.unansweredCount}
          </dd>
        </div>
      </dl>

      <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4">
        <Link
          href="/aptitude"
          className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
        >
          Back to Assessments
        </Link>
        <Link
          href="/dashboard"
          className="text-sm font-medium text-slate-600 hover:text-slate-900"
        >
          Return to Dashboard
        </Link>
      </div>
    </div>
  );
}
