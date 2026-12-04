"use client";

import { useState } from "react";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { useCohorts } from "../hooks/useCohorts";
import { analyticsService } from "../services/analyticsService";
import type {
  CohortDetailResponse,
  CohortType,
  StudentReadinessSummaryResponse,
} from "../types/analytics.types";
import { AnalyticsNavHeader } from "./AnalyticsNavHeader";

export function CohortsConsoleClient() {
  const { user, isLoading: authLoading } = useAuth();
  const isStaffOrAdmin =
    !authLoading && (user?.role === "STAFF" || user?.role === "ADMIN");
  const isDepartmentScoped =
    user?.role === "STAFF" &&
    (user.designation === "DEPARTMENT_COORDINATOR" ||
      user.designation === "DEPARTMENT_OFFICE");

  const { cohorts, isLoading, error, createCohort } =
    useCohorts(isStaffOrAdmin);

  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [cohortType, setCohortType] = useState<CohortType>("DYNAMIC");
  const [department, setDepartment] = useState("");
  const [passingYear, setPassingYear] = useState("2027");
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [selectedCohort, setSelectedCohort] =
    useState<CohortDetailResponse | null>(null);
  const [members, setMembers] = useState<StudentReadinessSummaryResponse[]>([]);

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault();
    setFormError(null);
    setSaving(true);
    try {
      const targetDept = isDepartmentScoped
        ? user?.department ?? ""
        : department.trim() || "ALL";
      const parsedYear =
        passingYear.trim() !== "" && !Number.isNaN(Number(passingYear))
          ? Number(passingYear)
          : null;
      await createCohort({
        name: name.trim(),
        description: description.trim() || undefined,
        cohortType,
        department: targetDept,
        targetPassingYear: parsedYear,
      });
      setName("");
      setDescription("");
    } catch (err) {
      setFormError(
        err instanceof ApiError ? err.message : "Unable to create cohort."
      );
    } finally {
      setSaving(false);
    }
  }

  async function handleInspectCohort(cohortId: string) {
    try {
      const [detail, memberPage] = await Promise.all([
        analyticsService.getCohort(cohortId),
        analyticsService.listCohortMembers(cohortId, 0, 50),
      ]);
      setSelectedCohort(detail);
      setMembers(memberPage.content);
    } catch (err) {
      setFormError(
        err instanceof ApiError ? err.message : "Unable to load cohort members."
      );
    }
  }

  if (authLoading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-slate-600">Loading cohorts...</p>
      </main>
    );
  }

  if (!isStaffOrAdmin) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-rose-700">
          Cohort governance is restricted to Staff and Platform Admins.
        </p>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
      <AnalyticsNavHeader
        title="Cohort & Batch Management"
        subtitle="Manage dynamic department/passing-year batches and curated training cohorts."
        activeHref="/analytics/cohorts"
        role={user?.role}
      />

      {error ? (
        <div
          role="alert"
          className="rounded-lg border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800"
        >
          {error}
        </div>
      ) : null}

      <section className="rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="text-base font-semibold text-slate-900">
          Create Cohort
        </h2>
        <form onSubmit={handleCreate} className="mt-4 grid gap-3 sm:grid-cols-3">
          <input
            type="text"
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Cohort name (e.g. CSE 2027 Placement)"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm"
          />
          <select
            value={cohortType}
            onChange={(e) => setCohortType(e.target.value as CohortType)}
            className="rounded-md border border-slate-300 px-3 py-2 text-sm"
          >
            <option value="DYNAMIC">DYNAMIC (Rule-based)</option>
            <option value="CURATED">CURATED (Explicit members)</option>
          </select>
          <input
            type="text"
            value={isDepartmentScoped ? user?.department ?? "" : department}
            disabled={isDepartmentScoped}
            onChange={(e) => setDepartment(e.target.value)}
            placeholder="Department (or ALL)"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm disabled:bg-slate-100"
          />
          <input
            type="text"
            value={passingYear}
            onChange={(e) => setPassingYear(e.target.value)}
            placeholder="Target passing year (e.g. 2027)"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm"
          />
          <input
            type="text"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder="Description (optional)"
            className="rounded-md border border-slate-300 px-3 py-2 text-sm sm:col-span-2"
          />
          <div className="sm:col-span-3 flex items-center gap-3">
            <button
              type="submit"
              disabled={saving}
              className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-60"
            >
              {saving ? "Creating..." : "Create Cohort"}
            </button>
            {formError ? (
              <span className="text-xs text-rose-700">{formError}</span>
            ) : null}
          </div>
        </form>
      </section>

      <section className="rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="text-base font-semibold text-slate-900">
          Configured Cohorts ({cohorts.length})
        </h2>
        <div className="mt-4 overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs uppercase text-slate-500">
              <tr>
                <th className="px-3 py-2">Name</th>
                <th className="px-3 py-2">Type</th>
                <th className="px-3 py-2">Scope</th>
                <th className="px-3 py-2">Members</th>
                <th className="px-3 py-2">Avg Readiness</th>
                <th className="px-3 py-2">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {cohorts.length === 0 ? (
                <tr>
                  <td
                    colSpan={6}
                    className="px-3 py-6 text-center text-slate-500"
                  >
                    {isLoading ? "Loading cohorts..." : "No cohorts created yet."}
                  </td>
                </tr>
              ) : (
                cohorts.map((cohort) => (
                  <tr key={cohort.id}>
                    <td className="px-3 py-2.5 font-medium text-slate-900">
                      {cohort.name}
                    </td>
                    <td className="px-3 py-2.5 text-xs">{cohort.cohortType}</td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">
                      {cohort.department} · {cohort.targetPassingYear ?? "All Years"}
                    </td>
                    <td className="px-3 py-2.5">{cohort.memberCount}</td>
                    <td className="px-3 py-2.5 font-medium">
                      {cohort.avgReadinessScore.toFixed(1)}%
                    </td>
                    <td className="px-3 py-2.5">
                      <button
                        type="button"
                        onClick={() => handleInspectCohort(cohort.id)}
                        className="rounded border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                      >
                        Inspect Members
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </section>

      {selectedCohort ? (
        <section className="rounded-lg border border-slate-200 bg-white p-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="text-base font-semibold text-slate-900">
                {selectedCohort.name} — Members ({selectedCohort.memberCount})
              </h3>
              <p className="text-xs text-slate-600">
                Ready: {selectedCohort.readyCount} · Developing:{" "}
                {selectedCohort.developingCount} · At-Risk:{" "}
                {selectedCohort.atRiskCount}
              </p>
            </div>
            <button
              type="button"
              onClick={() => analyticsService.downloadReadinessCsv({ cohortId: selectedCohort.id })}
              className="rounded border border-slate-300 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              Export Cohort CSV
            </button>
          </div>
          <ul className="mt-3 divide-y divide-slate-100 text-sm">
            {members.map((m) => (
              <li
                key={m.studentId}
                className="flex items-center justify-between py-2"
              >
                <div>
                  <span className="font-medium text-slate-900">
                    {m.studentName}
                  </span>{" "}
                  <span className="text-xs text-slate-500">
                    ({m.studentEmail})
                  </span>
                </div>
                <span className="font-medium text-slate-800">
                  {m.overallReadinessScore.toFixed(1)}% ({m.readinessBand})
                </span>
              </li>
            ))}
          </ul>
        </section>
      ) : null}
    </main>
  );
}
