"use client";

import { useState } from "react";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { useAnalyticsOverview } from "../hooks/useAnalyticsOverview";
import { useStudentReadiness } from "../hooks/useStudentReadiness";
import { useSyncStatus } from "../hooks/useSyncStatus";
import { analyticsService } from "../services/analyticsService";
import type { ReadinessBand } from "../types/analytics.types";
import { AnalyticsNavHeader } from "./AnalyticsNavHeader";
import { DataFreshnessBanner } from "./DataFreshnessBanner";

const BAND_BADGE: Record<ReadinessBand, string> = {
  READY: "border-emerald-200 bg-emerald-50 text-emerald-800",
  DEVELOPING: "border-amber-200 bg-amber-50 text-amber-800",
  AT_RISK: "border-rose-200 bg-rose-50 text-rose-800",
};

export function AnalyticsHubClient() {
  const { user, isLoading: authLoading } = useAuth();
  const isStudent = !authLoading && user?.role === "STUDENT";
  const isStaffOrAdmin =
    !authLoading && (user?.role === "STAFF" || user?.role === "ADMIN");
  const isDepartmentScoped =
    user?.role === "STAFF" &&
    (user.designation === "DEPARTMENT_COORDINATOR" ||
      user.designation === "DEPARTMENT_OFFICE");
  const canSync =
    user?.role === "ADMIN" ||
    (user?.role === "STAFF" && !isDepartmentScoped);

  const studentState = useStudentReadiness(isStudent);
  const staffState = useAnalyticsOverview(isStaffOrAdmin);
  const syncState = useSyncStatus(isStaffOrAdmin);

  const [exportingCsv, setExportingCsv] = useState(false);
  const [exportError, setExportError] = useState<string | null>(null);

  async function handleSync() {
    const updated = await syncState.triggerSync(false);
    if (updated) {
      await staffState.refresh();
    }
  }

  async function handleCsvExport() {
    setExportingCsv(true);
    setExportError(null);
    try {
      const parsedYear =
        staffState.passingYear.trim() !== "" &&
        !Number.isNaN(Number(staffState.passingYear))
          ? Number(staffState.passingYear)
          : undefined;
      await analyticsService.downloadReadinessCsv({
        department: staffState.department.trim() || undefined,
        passingYear: parsedYear,
        readinessBand: staffState.readinessBand || undefined,
      });
    } catch (err) {
      setExportError(
        err instanceof ApiError ? err.message : "CSV export failed."
      );
    } finally {
      setExportingCsv(false);
    }
  }

  if (authLoading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-slate-600">Loading analytics workspace...</p>
      </main>
    );
  }

  if (isStudent) {
    const data = studentState.readiness;
    return (
      <main className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
        <AnalyticsNavHeader
          title="Placement Readiness & Eligible Drives"
          subtitle="Track your combined aptitude and coding readiness against anonymized cohort benchmarks."
          activeHref="/analytics"
          role={user?.role}
        />

        {studentState.error ? (
          <div
            role="alert"
            className="rounded-lg border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800"
          >
            {studentState.error}
          </div>
        ) : null}

        {studentState.isLoading && !data ? (
          <p className="text-sm text-slate-600">
            Loading your readiness breakdown...
          </p>
        ) : data ? (
          <>
            <DataFreshnessBanner freshness={data.dataFreshness} />

            <section className="grid gap-4 sm:grid-cols-4">
              <article className="rounded-lg border border-slate-200 bg-white p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                  Overall Readiness
                </p>
                <p className="mt-2 text-3xl font-semibold text-slate-900">
                  {data.profile.overallReadinessScore.toFixed(1)}%
                </p>
                <span
                  className={`mt-2 inline-flex rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                    BAND_BADGE[data.profile.readinessBand]
                  }`}
                >
                  {data.profile.readinessBand}
                </span>
              </article>

              <article className="rounded-lg border border-slate-200 bg-white p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                  Aptitude Average
                </p>
                <p className="mt-2 text-3xl font-semibold text-slate-900">
                  {data.profile.aptitudeAvgPercentage.toFixed(1)}%
                </p>
                <p className="mt-1 text-xs text-slate-600">
                  {data.profile.aptitudePassedCount}/
                  {data.profile.aptitudeAttemptsCount} tests passed
                </p>
              </article>

              <article className="rounded-lg border border-slate-200 bg-white p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                  Coding Proficiency
                </p>
                <p className="mt-2 text-3xl font-semibold text-slate-900">
                  {data.profile.codingProblemsSolved} solved
                </p>
                <p className="mt-1 text-xs text-slate-600">
                  E:{data.profile.codingEasySolved} · M:
                  {data.profile.codingMediumSolved} · H:
                  {data.profile.codingHardSolved}
                </p>
              </article>

              <article className="rounded-lg border border-slate-200 bg-white p-5">
                <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                  Cohort Percentile
                </p>
                <p className="mt-2 text-3xl font-semibold text-slate-900">
                  {data.cohortBenchmarks.studentPercentile.toFixed(0)}th
                </p>
                <p className="mt-1 text-xs text-slate-600">
                  {data.cohortBenchmarks.department}{" "}
                  {data.cohortBenchmarks.passingYear ?? ""} (avg{" "}
                  {data.cohortBenchmarks.avgReadinessScore.toFixed(1)}%)
                </p>
              </article>
            </section>

            <section className="rounded-lg border border-slate-200 bg-white p-5">
              <h2 className="text-base font-semibold text-slate-900">
                Active Placement Drives
              </h2>
              {studentState.drives.length === 0 ? (
                <p className="mt-2 text-sm text-slate-600">
                  No active placement drives match your cohort yet.
                </p>
              ) : (
                <div className="mt-4 overflow-x-auto">
                  <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                    <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                      <tr>
                        <th className="px-3 py-2">Company</th>
                        <th className="px-3 py-2">Role</th>
                        <th className="px-3 py-2">Criteria</th>
                        <th className="px-3 py-2">Eligibility</th>
                        <th className="px-3 py-2">Stage</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {studentState.drives.map((drive) => (
                        <tr key={drive.driveId}>
                          <td className="px-3 py-2.5 font-medium text-slate-900">
                            {drive.companyName}
                          </td>
                          <td className="px-3 py-2.5 text-slate-700">
                            {drive.roleTitle}
                          </td>
                          <td className="px-3 py-2.5 text-xs text-slate-600">
                            Readiness &ge; {drive.minReadinessScore}% · Apt &ge;{" "}
                            {drive.minAptitudePercentage}% · Coding &ge;{" "}
                            {drive.minCodingSolved}
                          </td>
                          <td className="px-3 py-2.5">
                            <span
                              className={`inline-flex rounded-full border px-2 py-0.5 text-xs font-medium ${
                                drive.currentlyEligible
                                  ? "border-emerald-200 bg-emerald-50 text-emerald-800"
                                  : "border-slate-200 bg-slate-100 text-slate-700"
                              }`}
                            >
                              {drive.currentlyEligible
                                ? "Eligible"
                                : "Criteria Not Met"}
                            </span>
                          </td>
                          <td className="px-3 py-2.5 text-xs font-medium text-slate-800">
                            {drive.shortlistStage ?? drive.driveStatus}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            <section className="grid gap-4 lg:grid-cols-2">
              <article className="rounded-lg border border-slate-200 bg-white p-5">
                <h2 className="text-base font-semibold text-slate-900">
                  Recent Aptitude Attempts
                </h2>
                {data.recentAptitudeAttempts.length === 0 ? (
                  <p className="mt-2 text-sm text-slate-600">
                    No synced aptitude attempts yet.
                  </p>
                ) : (
                  <ul className="mt-3 divide-y divide-slate-100 text-sm">
                    {data.recentAptitudeAttempts.map((a) => (
                      <li
                        key={a.attemptId}
                        className="flex items-center justify-between py-2"
                      >
                        <div>
                          <p className="font-medium text-slate-900">
                            {a.testTitle}
                          </p>
                          <p className="text-xs text-slate-500">
                            {a.status} · Strikes: {a.strikeCount}
                          </p>
                        </div>
                        <span className="font-semibold text-slate-900">
                          {a.percentage.toFixed(1)}%
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </article>

              <article className="rounded-lg border border-slate-200 bg-white p-5">
                <h2 className="text-base font-semibold text-slate-900">
                  Recent Coding Submissions
                </h2>
                {data.recentCodingSubmissions.length === 0 ? (
                  <p className="mt-2 text-sm text-slate-600">
                    No synced coding submissions yet.
                  </p>
                ) : (
                  <ul className="mt-3 divide-y divide-slate-100 text-sm">
                    {data.recentCodingSubmissions.map((s) => (
                      <li
                        key={s.submissionId}
                        className="flex items-center justify-between py-2"
                      >
                        <div>
                          <p className="font-medium text-slate-900">
                            {s.problemTitle}
                          </p>
                          <p className="text-xs text-slate-500">
                            {s.language} · {s.difficulty} · {s.verdict}
                          </p>
                        </div>
                        <span className="font-semibold text-slate-900">
                          {s.scorePercentage.toFixed(0)}%
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </article>
            </section>
          </>
        ) : null}
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
      <AnalyticsNavHeader
        title="Placement Readiness & Cohort Overview"
        subtitle="Cross-service readiness metrics across Core Auth, Aptitude Assessments, and Coding Labs."
        activeHref="/analytics"
        role={user?.role}
      />

      <DataFreshnessBanner
        freshness={
          syncState.syncStatus?.dataFreshness ??
          staffState.overview?.dataFreshness ??
          null
        }
        canTriggerSync={canSync}
        isSyncing={syncState.isSyncing}
        syncError={syncState.error}
        onTriggerSync={handleSync}
      />

      {staffState.error ? (
        <div
          role="alert"
          className="rounded-lg border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800"
        >
          {staffState.error}
        </div>
      ) : null}

      {staffState.overview ? (
        <>
          <section className="grid gap-4 sm:grid-cols-4">
            <article className="rounded-lg border border-slate-200 bg-white p-5">
              <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                Students in Scope
              </p>
              <p className="mt-2 text-3xl font-semibold text-slate-900">
                {staffState.overview.totalStudents}
              </p>
              <p className="mt-1 text-xs text-slate-600">
                Scope: {staffState.overview.scopeDepartment}
              </p>
            </article>

            <article className="rounded-lg border border-slate-200 bg-white p-5">
              <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                Avg Readiness
              </p>
              <p className="mt-2 text-3xl font-semibold text-slate-900">
                {staffState.overview.avgReadinessScore.toFixed(1)}%
              </p>
              <p className="mt-1 text-xs text-slate-600">
                Ready: {staffState.overview.readyCount} · Developing:{" "}
                {staffState.overview.developingCount}
              </p>
            </article>

            <article className="rounded-lg border border-slate-200 bg-white p-5">
              <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                Avg Aptitude
              </p>
              <p className="mt-2 text-3xl font-semibold text-slate-900">
                {staffState.overview.avgAptitudePercentage.toFixed(1)}%
              </p>
              <p className="mt-1 text-xs text-slate-600">
                Finalized test average
              </p>
            </article>

            <article className="rounded-lg border border-slate-200 bg-white p-5">
              <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                Avg Coding Solved
              </p>
              <p className="mt-2 text-3xl font-semibold text-slate-900">
                {staffState.overview.avgCodingSolved.toFixed(1)}
              </p>
              <p className="mt-1 text-xs text-slate-600">
                At-Risk: {staffState.overview.atRiskCount}
              </p>
            </article>
          </section>

          {staffState.overview.departmentBreakdown.length > 0 ? (
            <section className="rounded-lg border border-slate-200 bg-white p-5">
              <h2 className="text-base font-semibold text-slate-900">
                Department Readiness Breakdown
              </h2>
              <div className="mt-4 overflow-x-auto">
                <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                  <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="px-3 py-2">Department</th>
                      <th className="px-3 py-2">Students</th>
                      <th className="px-3 py-2">Ready</th>
                      <th className="px-3 py-2">Developing</th>
                      <th className="px-3 py-2">At Risk</th>
                      <th className="px-3 py-2">Avg Readiness</th>
                      <th className="px-3 py-2">Avg Aptitude</th>
                      <th className="px-3 py-2">Avg Solved</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {staffState.overview.departmentBreakdown.map((dept) => (
                      <tr key={dept.department}>
                        <td className="px-3 py-2 font-medium text-slate-900">
                          {dept.department}
                        </td>
                        <td className="px-3 py-2">{dept.totalStudents}</td>
                        <td className="px-3 py-2 text-emerald-700">
                          {dept.readyCount}
                        </td>
                        <td className="px-3 py-2 text-amber-700">
                          {dept.developingCount}
                        </td>
                        <td className="px-3 py-2 text-rose-700">
                          {dept.atRiskCount}
                        </td>
                        <td className="px-3 py-2 font-medium">
                          {dept.avgReadinessScore.toFixed(1)}%
                        </td>
                        <td className="px-3 py-2">
                          {dept.avgAptitudePercentage.toFixed(1)}%
                        </td>
                        <td className="px-3 py-2">
                          {dept.avgCodingSolved.toFixed(1)}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          ) : null}
        </>
      ) : null}

      <section className="rounded-lg border border-slate-200 bg-white p-5">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-base font-semibold text-slate-900">
              Student Readiness Directory ({staffState.totalElements})
            </h2>
            <p className="text-xs text-slate-500">
              Regular and lateral-entry students are grouped by department and
              passing year.
            </p>
          </div>
          <button
            type="button"
            onClick={handleCsvExport}
            disabled={exportingCsv}
            className="print:hidden rounded-md border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60"
          >
            {exportingCsv ? "Exporting CSV..." : "Export Readiness CSV"}
          </button>
        </div>

        {exportError ? (
          <p role="alert" className="mt-2 text-xs text-rose-700">
            {exportError}
          </p>
        ) : null}

        <div className="print:hidden mt-4 grid gap-3 sm:grid-cols-4">
          {!isDepartmentScoped ? (
            <input
              type="text"
              value={staffState.department}
              onChange={(e) => staffState.setDepartment(e.target.value)}
              placeholder="Department (e.g. CSE)"
              aria-label="Filter by department"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
          ) : null}
          <input
            type="text"
            value={staffState.passingYear}
            onChange={(e) => staffState.setPassingYear(e.target.value)}
            placeholder="Passing Year (e.g. 2027)"
            aria-label="Filter by passing year"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm"
          />
          <select
            value={staffState.readinessBand}
            onChange={(e) =>
              staffState.setReadinessBand(e.target.value as ReadinessBand | "")
            }
            aria-label="Filter by readiness band"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="">All Readiness Bands</option>
            <option value="READY">READY</option>
            <option value="DEVELOPING">DEVELOPING</option>
            <option value="AT_RISK">AT_RISK</option>
          </select>
          <input
            type="search"
            value={staffState.search}
            onChange={(e) => staffState.setSearch(e.target.value)}
            placeholder="Search name or email..."
            aria-label="Search students"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm"
          />
        </div>

        <div className="mt-4 overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs uppercase text-slate-500">
              <tr>
                <th className="px-3 py-2">Student</th>
                <th className="px-3 py-2">Cohort</th>
                <th className="px-3 py-2">Aptitude</th>
                <th className="px-3 py-2">Coding Solved</th>
                <th className="px-3 py-2">Readiness</th>
                <th className="px-3 py-2">Band</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {staffState.students.length === 0 ? (
                <tr>
                  <td
                    colSpan={6}
                    className="px-3 py-6 text-center text-sm text-slate-500"
                  >
                    {staffState.isLoading
                      ? "Loading student readiness..."
                      : "No student records matched the current filters."}
                  </td>
                </tr>
              ) : (
                staffState.students.map((student) => (
                  <tr key={student.studentId}>
                    <td className="px-3 py-2.5">
                      <p className="font-medium text-slate-900">
                        {student.studentName}
                      </p>
                      <p className="text-xs text-slate-500">
                        {student.studentEmail}
                      </p>
                    </td>
                    <td className="px-3 py-2.5 text-xs text-slate-700">
                      {student.department} · {student.passingYear ?? "—"}
                    </td>
                    <td className="px-3 py-2.5">
                      {student.aptitudeAvgPercentage.toFixed(1)}% (
                      {student.aptitudeAttemptsCount})
                    </td>
                    <td className="px-3 py-2.5">
                      {student.codingProblemsSolved}
                    </td>
                    <td className="px-3 py-2.5 font-semibold text-slate-900">
                      {student.overallReadinessScore.toFixed(1)}%
                    </td>
                    <td className="px-3 py-2.5">
                      <span
                        className={`inline-flex rounded-full border px-2 py-0.5 text-xs font-medium ${
                          BAND_BADGE[student.readinessBand]
                        }`}
                      >
                        {student.readinessBand}
                      </span>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {staffState.totalPages > 1 ? (
          <div className="print:hidden mt-4 flex items-center justify-between text-xs text-slate-600">
            <span>
              Page {staffState.page + 1} of {staffState.totalPages}
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={staffState.page <= 0}
                onClick={() => staffState.setPage(staffState.page - 1)}
                className="rounded border border-slate-300 px-2.5 py-1 disabled:opacity-50"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={staffState.page + 1 >= staffState.totalPages}
                onClick={() => staffState.setPage(staffState.page + 1)}
                className="rounded border border-slate-300 px-2.5 py-1 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        ) : null}
      </section>
    </main>
  );
}
