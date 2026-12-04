"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { describeUserScope } from "@/modules/auth/utils/kprietEmailPolicy";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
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
      <div className="min-h-screen bg-brand-mist px-6 py-12">
        <div className="mx-auto flex max-w-5xl items-center gap-3 rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs">
          <SpinnerIcon />
          <span>Loading Aptitude Assessment Hub...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Aptitude Assessments" maxWidthClass="max-w-5xl">
        <div className="flex items-center gap-3">
          <Link
            href="/dashboard"
            className="rounded-md border border-brand-foil-silver/60 px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
          >
            Dashboard
          </Link>
          {user && user.role !== "STUDENT" && (
            <Link
              href="/aptitude/manage"
              className="rounded-md bg-brand-deep-teal px-3.5 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
            >
              Open Staff Workspace
            </Link>
          )}
        </div>
      </BrandHeader>

      <main className="mx-auto w-full max-w-5xl flex-1 space-y-8 px-6 py-8">
        <div>
          <h1 className="font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
            Aptitude Assessments
          </h1>
        </div>

        {user && (
          <div className="rounded-xl border border-brand-navy-20 border-l-4 border-l-brand-navy bg-brand-white p-5 shadow-xs">
            <p className="text-sm font-semibold text-brand-navy">{user.name}</p>
            <p className="mt-1 text-xs text-brand-slate">
              {describeUserScope(
                user.designation,
                user.department,
                user.passingYear
              )}
            </p>
          </div>
        )}

        {user && user.role !== "STUDENT" ? (
          <div className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 shadow-xs">
            <h2 className="font-display text-lg font-bold text-brand-navy">
              Staff &amp; Department Assessment Console
            </h2>
            <p className="mt-2 text-sm text-brand-slate">
              Manage question banks, create cohort-targeted assessments, assign
              candidates, and inspect proctoring reports in the management
              workspace.
            </p>
            <Link
              href="/aptitude/manage"
              className="mt-4 inline-flex rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
            >
              Go to Assessment Management
            </Link>
          </div>
        ) : (
          <>
            {errorMessage && (
              <div
                role="alert"
                className="rounded-lg border border-brand-maroon/40 bg-brand-maroon-15 px-4 py-3 text-sm font-medium text-brand-navy"
              >
                {errorMessage}
              </div>
            )}

            <section aria-labelledby="assigned-tests-heading">
              <h2
                id="assigned-tests-heading"
                className="mb-4 font-display text-lg font-bold text-brand-navy"
              >
                Available Assessments
              </h2>

              {tests.length === 0 ? (
                <div className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs">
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
                        className="flex flex-col justify-between rounded-xl border border-brand-navy-20 border-t-2 border-t-brand-navy bg-brand-white p-5 shadow-xs"
                      >
                        <div>
                          <div className="flex items-start justify-between gap-2">
                            <h3 className="font-display text-base font-bold text-brand-navy">
                              {test.title}
                            </h3>
                            <span
                              className={
                                test.proctoringRequired
                                  ? "rounded-full border border-brand-deep-teal/30 bg-brand-deep-teal-15 px-2.5 py-0.5 text-xs font-medium text-brand-navy"
                                  : "rounded-full border border-brand-sage-teal/40 bg-brand-sage-teal-30 px-2.5 py-0.5 text-xs font-medium text-brand-navy"
                              }
                            >
                              {test.proctoringRequired
                                ? "AI-Proctored"
                                : "Standard"}
                            </span>
                          </div>
                          {test.description && (
                            <p className="mt-2 text-sm text-brand-slate">
                              {test.description}
                            </p>
                          )}
                          <dl className="mt-4 grid grid-cols-3 gap-2 text-xs text-brand-slate">
                            <div>
                              <dt className="text-brand-slate">Duration</dt>
                              <dd className="font-medium text-brand-navy">
                                {test.durationMinutes} min
                              </dd>
                            </div>
                            <div>
                              <dt className="text-brand-slate">Questions</dt>
                              <dd className="font-medium text-brand-navy">
                                {test.questionCount}
                              </dd>
                            </div>
                            <div>
                              <dt className="text-brand-slate">Max Marks</dt>
                              <dd className="font-medium text-brand-navy">
                                {test.totalMarks}
                              </dd>
                            </div>
                          </dl>
                        </div>

                        <div className="mt-5 flex items-center justify-between border-t border-brand-navy-10 pt-4">
                          <span className="text-xs font-medium text-brand-slate">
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
                            className="rounded-md bg-brand-deep-teal px-3.5 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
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
                className="mb-4 font-display text-lg font-bold text-brand-navy"
              >
                My Attempt History
              </h2>
              {attempts.length === 0 ? (
                <div className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs">
                  You have not attempted any aptitude tests yet.
                </div>
              ) : (
                <div className="overflow-x-auto rounded-xl border border-brand-navy-20 bg-brand-white shadow-xs">
                  <table className="min-w-full divide-y divide-brand-navy-20 text-left text-sm">
                    <thead>
                      <tr className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                        <th className="px-4 py-3">Assessment</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-4 py-3">Score</th>
                        <th className="px-4 py-3">Strikes</th>
                        <th className="px-4 py-3 text-right">Details</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-brand-navy-10">
                      {attempts.map((attempt) => (
                        <tr key={attempt.attemptId}>
                          <td className="px-4 py-3 font-medium text-brand-navy">
                            {attempt.testTitle}
                          </td>
                          <td className="px-4 py-3 text-xs font-medium text-brand-navy">
                            {attempt.status}
                          </td>
                          <td className="px-4 py-3 text-brand-slate">
                            {attempt.rawScore} / {attempt.maxScore} (
                            {attempt.percentage}%)
                          </td>
                          <td className="px-4 py-3 text-brand-slate">
                            {attempt.strikeCount} / {attempt.maxStrikes}
                          </td>
                          <td className="px-4 py-3 text-right">
                            <Link
                              href={`/aptitude/${attempt.testId}/result?attemptId=${encodeURIComponent(attempt.attemptId)}`}
                              className="text-xs font-medium text-brand-deep-teal underline-offset-4 hover:underline"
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

      <BrandFooter maxWidthClass="max-w-5xl" />
    </div>
  );
}
