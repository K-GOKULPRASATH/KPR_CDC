"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { describeUserScope } from "@/modules/auth/utils/kprietEmailPolicy";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { aptitudeService } from "@/modules/aptitude/services/aptitudeService";
import type {
  StudentAttemptSummaryResponse,
  StudentTestListItemResponse,
} from "@/modules/aptitude/types/aptitude.types";

export function AptitudeHubClient() {
  const { user, isLoading: authLoading } = useAuth();
  const [tests, setTests] = useState<StudentTestListItemResponse[]>([]);
  const [attempts, setAttempts] = useState<StudentAttemptSummaryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  useEffect(() => {
    if (authLoading || !user || user.role !== "STUDENT") {
      return;
    }

    let cancelled = false;
    Promise.all([
      aptitudeService.listEligibleTests(),
      aptitudeService.listMyAttempts(),
    ])
      .then(([testList, attemptList]) => {
        if (!cancelled) {
          setTests(testList);
          setAttempts(attemptList);
          setErrorMessage(null);
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setErrorMessage(
            error instanceof ApiError
              ? error.detail
              : "Unable to load aptitude assessments."
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [authLoading, user]);

  const effectiveLoading =
    authLoading || (user?.role === "STUDENT" && isLoading);

  if (effectiveLoading) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <div className="mx-auto flex max-w-5xl items-center gap-3 rounded-lg border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs">
          <SpinnerIcon />
          <span>Loading Aptitude Assessment Hub...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-4 px-6 py-4">
          <div className="flex items-center gap-3">
            <Link
              href="/dashboard"
              className="text-sm font-medium text-slate-600 hover:text-slate-900"
            >
              Dashboard
            </Link>
            <span aria-hidden="true" className="text-slate-300">
              /
            </span>
            <h1 className="text-base font-semibold text-slate-900">
              Aptitude Assessments
            </h1>
          </div>
          {user && user.role !== "STUDENT" && (
            <Link
              href="/aptitude/manage"
              className="rounded-md bg-slate-900 px-3.5 py-1.5 text-sm font-medium text-white hover:bg-slate-800"
            >
              Open Staff Workspace
            </Link>
          )}
        </div>
      </header>

      <main className="mx-auto max-w-5xl space-y-8 px-6 py-8">
        {user && (
          <div className="rounded-xl border border-slate-200 bg-white p-5 shadow-xs">
            <p className="text-sm font-semibold text-slate-900">{user.name}</p>
            <p className="mt-1 text-xs text-slate-600">
              {describeUserScope(
                user.designation,
                user.department,
                user.passingYear
              )}
            </p>
          </div>
        )}

        {user && user.role !== "STUDENT" ? (
          <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
            <h2 className="text-base font-semibold text-slate-900">
              Staff &amp; Department Assessment Console
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              Manage question banks, create cohort-targeted assessments, assign
              candidates, and inspect proctoring reports in the management
              workspace.
            </p>
            <Link
              href="/aptitude/manage"
              className="mt-4 inline-flex rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
            >
              Go to Assessment Management
            </Link>
          </div>
        ) : (
          <>
            {errorMessage && (
              <div
                role="alert"
                className="rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
              >
                {errorMessage}
              </div>
            )}

            <section aria-labelledby="assigned-tests-heading">
              <h2
                id="assigned-tests-heading"
                className="mb-4 text-base font-semibold text-slate-900"
              >
                Available Assessments
              </h2>

              {tests.length === 0 ? (
                <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs">
                  No published aptitude tests are currently assigned to your
                  cohort.
                </div>
              ) : (
                <div className="grid gap-4 sm:grid-cols-2">
                  {tests.map((test) => {
                    const completed =
                      test.attemptStatus &&
                      test.attemptStatus !== "IN_PROGRESS";
                    return (
                      <article
                        key={test.id}
                        className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-xs"
                      >
                        <div>
                          <div className="flex items-start justify-between gap-2">
                            <h3 className="text-sm font-semibold text-slate-900">
                              {test.title}
                            </h3>
                            <span className="rounded-full border border-slate-200 bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700">
                              {test.proctoringRequired
                                ? "AI-Proctored"
                                : "Standard"}
                            </span>
                          </div>
                          {test.description && (
                            <p className="mt-2 text-sm text-slate-600">
                              {test.description}
                            </p>
                          )}
                          <dl className="mt-4 grid grid-cols-3 gap-2 text-xs text-slate-600">
                            <div>
                              <dt className="text-slate-400">Duration</dt>
                              <dd className="font-medium text-slate-800">
                                {test.durationMinutes} min
                              </dd>
                            </div>
                            <div>
                              <dt className="text-slate-400">Questions</dt>
                              <dd className="font-medium text-slate-800">
                                {test.questionCount}
                              </dd>
                            </div>
                            <div>
                              <dt className="text-slate-400">Max Marks</dt>
                              <dd className="font-medium text-slate-800">
                                {test.totalMarks}
                              </dd>
                            </div>
                          </dl>
                        </div>

                        <div className="mt-5 flex items-center justify-between border-t border-slate-100 pt-4">
                          <span className="text-xs font-medium text-slate-500">
                            {test.attemptStatus
                              ? `Status: ${test.attemptStatus}`
                              : "Not started"}
                          </span>
                          <Link
                            href={
                              completed && test.attemptId
                                ? `/aptitude/${test.id}/result?attemptId=${encodeURIComponent(test.attemptId)}`
                                : `/aptitude/${test.id}`
                            }
                            className="rounded-md bg-slate-900 px-3.5 py-1.5 text-xs font-medium text-white hover:bg-slate-800"
                          >
                            {completed
                              ? "View Result"
                              : test.attemptStatus === "IN_PROGRESS"
                                ? "Resume Exam"
                                : "Start Assessment"}
                          </Link>
                        </div>
                      </article>
                    );
                  })}
                </div>
              )}
            </section>

            <section aria-labelledby="past-attempts-heading">
              <h2
                id="past-attempts-heading"
                className="mb-4 text-base font-semibold text-slate-900"
              >
                My Attempt History
              </h2>
              {attempts.length === 0 ? (
                <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs">
                  You have not attempted any aptitude tests yet.
                </div>
              ) : (
                <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-xs">
                  <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                    <thead>
                      <tr className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                        <th className="px-4 py-3">Assessment</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-4 py-3">Score</th>
                        <th className="px-4 py-3">Strikes</th>
                        <th className="px-4 py-3 text-right">Details</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {attempts.map((attempt) => (
                        <tr key={attempt.attemptId}>
                          <td className="px-4 py-3 font-medium text-slate-900">
                            {attempt.testTitle}
                          </td>
                          <td className="px-4 py-3 text-xs font-medium text-slate-700">
                            {attempt.status}
                          </td>
                          <td className="px-4 py-3 text-slate-700">
                            {attempt.rawScore} / {attempt.maxScore} (
                            {attempt.percentage}%)
                          </td>
                          <td className="px-4 py-3 text-slate-700">
                            {attempt.strikeCount} / {attempt.maxStrikes}
                          </td>
                          <td className="px-4 py-3 text-right">
                            <Link
                              href={`/aptitude/${attempt.testId}/result?attemptId=${encodeURIComponent(attempt.attemptId)}`}
                              className="text-xs font-medium text-slate-900 underline-offset-4 hover:underline"
                            >
                              View Result
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </>
        )}
      </main>
    </div>
  );
}
