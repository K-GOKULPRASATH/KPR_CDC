"use client";

import { useState } from "react";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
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
        <p className="text-sm text-brand-slate">Loading cohorts...</p>
      </main>
    );
  }

  if (!isStaffOrAdmin) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm font-medium text-brand-maroon">
          Cohort governance is restricted to Staff and Platform Admins.
        </p>
      </main>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy print:bg-brand-white">
      <BrandHeader subtitle="Cohort Management" />
      <main className="mx-auto w-full max-w-6xl flex-1 space-y-6 px-4 py-8 sm:px-6">
        <AnalyticsNavHeader
          title="Cohort & Batch Management"
          subtitle="Manage dynamic department/passing-year batches and curated training cohorts."
          activeHref="/analytics/cohorts"
          role={user?.role}
        />

        {error ? (
          <div
            role="alert"
            className="rounded-lg border border-brand-maroon/40 bg-brand-maroon-15 p-4 text-sm font-medium text-brand-navy"
          >
            {error}
          </div>
        ) : null}

        <section className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
          <h2 className="font-display text-lg font-bold text-brand-navy">
            Create Cohort
          </h2>
          <form onSubmit={handleCreate} className="mt-4 grid gap-3 sm:grid-cols-3">
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Cohort name (e.g. CSE 2027 Placement)"
              className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
            />
            <select
              value={cohortType}
              onChange={(e) => setCohortType(e.target.value as CohortType)}
              className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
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
              className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy disabled:bg-brand-mist"
            />
            <input
              type="text"
              value={passingYear}
              onChange={(e) => setPassingYear(e.target.value)}
              placeholder="Target passing year (e.g. 2027)"
              className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
            />
            <input
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Description (optional)"
              className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none sm:col-span-2"
            />
            <div className="sm:col-span-3 flex items-center gap-3">
              <button
                type="submit"
                disabled={saving}
                className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 disabled:opacity-60"
              >
                {saving ? "Creating..." : "Create Cohort"}
              </button>
              {formError ? (
                <span className="text-xs font-medium text-brand-maroon">{formError}</span>
              ) : null}
            </div>
          </form>
        </section>

        <section className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
          <h2 className="font-display text-lg font-bold text-brand-navy">
            Configured Cohorts ({cohorts.length})
          </h2>
          <div className="mt-4 overflow-x-auto">
            <table className="min-w-full divide-y divide-brand-navy-20 text-left text-sm">
              <thead className="bg-brand-mist text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                <tr>
                  <th className="px-3 py-2">Name</th>
                  <th className="px-3 py-2">Type</th>
                  <th className="px-3 py-2">Scope</th>
                  <th className="px-3 py-2">Members</th>
                  <th className="px-3 py-2">Avg Readiness</th>
                  <th className="px-3 py-2">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-brand-navy-10">
                {cohorts.length === 0 ? (
                  <tr>
                    <td
                      colSpan={6}
                      className="px-3 py-6 text-center text-brand-slate"
                    >
                      {isLoading ? "Loading cohorts..." : "No cohorts created yet."}
                    </td>
                  </tr>
                ) : (
                  cohorts.map((cohort) => (
                    <tr key={cohort.id}>
                      <td className="px-3 py-2.5 font-medium text-brand-navy">
                        {cohort.name}
                      </td>
                      <td className="px-3 py-2.5 text-xs text-brand-navy">{cohort.cohortType}</td>
                      <td className="px-3 py-2.5 text-xs text-brand-slate">
                        {cohort.department} · {cohort.targetPassingYear ?? "All Years"}
                      </td>
                      <td className="px-3 py-2.5 text-brand-navy">{cohort.memberCount}</td>
                      <td className="px-3 py-2.5 font-medium text-brand-navy">
                        {cohort.avgReadinessScore.toFixed(1)}%
                      </td>
                      <td className="px-3 py-2.5">
                        <button
                          type="button"
                          onClick={() => handleInspectCohort(cohort.id)}
                          className="rounded border border-brand-navy-20 bg-brand-white px-2.5 py-1 text-xs font-medium text-brand-navy hover:bg-brand-mist"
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
          <section className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h3 className="font-display text-lg font-bold text-brand-navy">
                  {selectedCohort.name} — Members ({selectedCohort.memberCount})
                </h3>
                <p className="text-xs text-brand-slate">
                  Ready: {selectedCohort.readyCount} · Developing:{" "}
                  {selectedCohort.developingCount} · At-Risk:{" "}
                  {selectedCohort.atRiskCount}
                </p>
              </div>
              <button
                type="button"
                onClick={() => analyticsService.downloadReadinessCsv({ cohortId: selectedCohort.id })}
                className="rounded border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-xs font-medium text-brand-navy hover:bg-brand-mist"
              >
                Export Cohort CSV
              </button>
            </div>
            <ul className="mt-3 divide-y divide-brand-navy-10 text-sm">
              {members.map((m) => (
                <li
                  key={m.studentId}
                  className="flex items-center justify-between py-2"
                >
                  <div>
                    <span className="font-medium text-brand-navy">
                      {m.studentName}
                    </span>{" "}
                    <span className="text-xs text-brand-slate">
                      ({m.studentEmail})
                    </span>
                  </div>
                  <span className="font-medium text-brand-navy">
                    {m.overallReadinessScore.toFixed(1)}% ({m.readinessBand})
                  </span>
                </li>
              ))}
            </ul>
          </section>
        ) : null}
      </main>
      <BrandFooter />
    </div>
  );
}
