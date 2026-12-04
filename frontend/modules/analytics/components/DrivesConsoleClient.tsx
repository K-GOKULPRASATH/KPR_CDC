"use client";

import { useState } from "react";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { usePlacementDrives } from "../hooks/usePlacementDrives";
import { analyticsService } from "../services/analyticsService";
import type {
  DriveShortlistEntryResponse,
  DriveStatus,
  PlacementDriveDetailResponse,
  ShortlistStage,
} from "../types/analytics.types";
import { AnalyticsNavHeader } from "./AnalyticsNavHeader";

export function DrivesConsoleClient() {
  const { user, isLoading: authLoading } = useAuth();
  const isStaffOrAdmin =
    !authLoading && (user?.role === "STAFF" || user?.role === "ADMIN");
  const canManageDrives =
    user?.role === "ADMIN" ||
    (user?.role === "STAFF" &&
      (user.designation === "PLACEMENT_OFFICER" ||
        user.designation === "DIRECTOR_OF_PLACEMENT"));
  const isDepartmentScoped =
    user?.role === "STAFF" &&
    (user.designation === "DEPARTMENT_COORDINATOR" ||
      user.designation === "DEPARTMENT_OFFICE");

  const { drives, isLoading, error, createDrive, refresh } =
    usePlacementDrives(isStaffOrAdmin);

  const [companyName, setCompanyName] = useState("");
  const [roleTitle, setRoleTitle] = useState("");
  const [departmentsCsv, setDepartmentsCsv] = useState("ALL");
  const [targetYear, setTargetYear] = useState("2027");
  const [minReadiness, setMinReadiness] = useState("60");
  const [minAptitude, setMinAptitude] = useState("50");
  const [minCodingSolved, setMinCodingSolved] = useState("2");
  const [maxStrikes, setMaxStrikes] = useState("2");
  const [status, setStatus] = useState<DriveStatus>("OPEN");
  const [actionMessage, setActionMessage] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [selectedDrive, setSelectedDrive] =
    useState<PlacementDriveDetailResponse | null>(null);
  const [shortlist, setShortlist] = useState<DriveShortlistEntryResponse[]>([]);

  async function handleCreateDrive(e: React.FormEvent) {
    e.preventDefault();
    setActionError(null);
    setActionMessage(null);
    try {
      const eligibleDepartments = departmentsCsv
        .split(",")
        .map((s) => s.trim())
        .filter(Boolean);
      await createDrive({
        companyName: companyName.trim(),
        roleTitle: roleTitle.trim(),
        eligibleDepartments:
          eligibleDepartments.length > 0 ? eligibleDepartments : ["ALL"],
        targetPassingYear: Number(targetYear) || 2027,
        minReadinessScore: Number(minReadiness) || 0,
        minAptitudePercentage: Number(minAptitude) || 0,
        minCodingSolved: Number(minCodingSolved) || 0,
        maxProctoringStrikes: Number(maxStrikes) || 0,
        excludeEliminated: true,
        status,
      });
      setCompanyName("");
      setRoleTitle("");
      setActionMessage("Placement drive created.");
    } catch (err) {
      setActionError(
        err instanceof ApiError ? err.message : "Failed to create drive."
      );
    }
  }

  async function loadDriveShortlist(driveId: string) {
    setActionError(null);
    try {
      const [detail, entries] = await Promise.all([
        analyticsService.getDrive(driveId),
        analyticsService.listDriveShortlist(driveId, { page: 0, size: 50 }),
      ]);
      setSelectedDrive(detail);
      setShortlist(entries.content);
    } catch (err) {
      setActionError(
        err instanceof ApiError ? err.message : "Unable to load shortlist."
      );
    }
  }

  async function handleGenerateShortlist(driveId: string) {
    setActionError(null);
    setActionMessage(null);
    try {
      const summary = await analyticsService.generateDriveShortlist(driveId);
      setActionMessage(
        `Shortlist generated: ${summary.newlyAddedCount} newly added, ${summary.existingPreservedCount} existing preserved.`
      );
      await Promise.all([refresh(), loadDriveShortlist(driveId)]);
    } catch (err) {
      setActionError(
        err instanceof ApiError ? err.message : "Failed to generate shortlist."
      );
    }
  }

  async function handleStageUpdate(
    driveId: string,
    studentId: string,
    nextStage: ShortlistStage
  ) {
    setActionError(null);
    try {
      await analyticsService.updateShortlistStage(driveId, studentId, {
        stage: nextStage,
      });
      await loadDriveShortlist(driveId);
    } catch (err) {
      setActionError(
        err instanceof ApiError ? err.message : "Unable to update stage."
      );
    }
  }

  if (authLoading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-slate-600">Loading placement drives...</p>
      </main>
    );
  }

  if (!isStaffOrAdmin) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-rose-700">
          Placement drive management is restricted to Staff and Admins.
        </p>
      </main>
    );
  }

  const allowedStages: ShortlistStage[] = isDepartmentScoped
    ? ["ELIGIBLE", "SHORTLISTED"]
    : [
        "ELIGIBLE",
        "SHORTLISTED",
        "INTERVIEWING",
        "SELECTED",
        "REJECTED",
        "WITHDRAWN",
      ];

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
      <AnalyticsNavHeader
        title="Placement Drives & Shortlisting"
        subtitle="Configure eligibility criteria, generate auditable candidate shortlists, and export drive rosters."
        activeHref="/analytics/drives"
        role={user?.role}
      />

      {error || actionError ? (
        <div
          role="alert"
          className="rounded-lg border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800"
        >
          {actionError ?? error}
        </div>
      ) : null}

      {actionMessage ? (
        <div
          role="status"
          className="rounded-lg border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800"
        >
          {actionMessage}
        </div>
      ) : null}

      {canManageDrives ? (
        <section className="rounded-lg border border-slate-200 bg-white p-5">
          <h2 className="text-base font-semibold text-slate-900">
            Create Placement Drive
          </h2>
          <form
            onSubmit={handleCreateDrive}
            className="mt-4 grid gap-3 sm:grid-cols-4"
          >
            <input
              type="text"
              required
              value={companyName}
              onChange={(e) => setCompanyName(e.target.value)}
              placeholder="Company name"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="text"
              required
              value={roleTitle}
              onChange={(e) => setRoleTitle(e.target.value)}
              placeholder="Role title"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="text"
              value={departmentsCsv}
              onChange={(e) => setDepartmentsCsv(e.target.value)}
              placeholder="Departments (CSE, CSBS or ALL)"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              value={targetYear}
              onChange={(e) => setTargetYear(e.target.value)}
              placeholder="Passing Year"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              step="0.5"
              value={minReadiness}
              onChange={(e) => setMinReadiness(e.target.value)}
              placeholder="Min Readiness %"
              aria-label="Minimum readiness score"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              step="0.5"
              value={minAptitude}
              onChange={(e) => setMinAptitude(e.target.value)}
              placeholder="Min Aptitude %"
              aria-label="Minimum aptitude percentage"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              value={minCodingSolved}
              onChange={(e) => setMinCodingSolved(e.target.value)}
              placeholder="Min Coding Solved"
              aria-label="Minimum coding problems solved"
              className="rounded-md border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="flex gap-2">
              <input
                type="number"
                value={maxStrikes}
                onChange={(e) => setMaxStrikes(e.target.value)}
                placeholder="Max Strikes"
                aria-label="Maximum proctoring strikes"
                className="w-1/2 rounded-md border border-slate-300 px-3 py-2 text-sm"
              />
              <select
                value={status}
                onChange={(e) => setStatus(e.target.value as DriveStatus)}
                className="w-1/2 rounded-md border border-slate-300 px-2 py-2 text-sm"
              >
                <option value="OPEN">OPEN</option>
                <option value="DRAFT">DRAFT</option>
                <option value="SHORTLISTING">SHORTLISTING</option>
              </select>
            </div>
            <div className="sm:col-span-4">
              <button
                type="submit"
                className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
              >
                Create Drive
              </button>
            </div>
          </form>
        </section>
      ) : null}

      <section className="rounded-lg border border-slate-200 bg-white p-5">
        <h2 className="text-base font-semibold text-slate-900">
          Placement Drives ({drives.length})
        </h2>
        <div className="mt-4 overflow-x-auto">
          <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
            <thead className="bg-slate-50 text-xs uppercase text-slate-500">
              <tr>
                <th className="px-3 py-2">Company &amp; Role</th>
                <th className="px-3 py-2">Scope</th>
                <th className="px-3 py-2">Thresholds</th>
                <th className="px-3 py-2">Status</th>
                <th className="px-3 py-2">Shortlisted</th>
                <th className="px-3 py-2">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {drives.length === 0 ? (
                <tr>
                  <td
                    colSpan={6}
                    className="px-3 py-6 text-center text-slate-500"
                  >
                    {isLoading ? "Loading drives..." : "No placement drives found."}
                  </td>
                </tr>
              ) : (
                drives.map((drive) => (
                  <tr key={drive.id}>
                    <td className="px-3 py-2.5">
                      <p className="font-medium text-slate-900">
                        {drive.companyName}
                      </p>
                      <p className="text-xs text-slate-600">{drive.roleTitle}</p>
                    </td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">
                      {drive.eligibleDepartments.join(", ")} ·{" "}
                      {drive.targetPassingYear}
                    </td>
                    <td className="px-3 py-2.5 text-xs text-slate-600">
                      R &ge; {drive.minReadinessScore}% · A &ge;{" "}
                      {drive.minAptitudePercentage}% · C &ge;{" "}
                      {drive.minCodingSolved}
                    </td>
                    <td className="px-3 py-2.5 text-xs font-medium">
                      {drive.status}
                    </td>
                    <td className="px-3 py-2.5">{drive.shortlistCount}</td>
                    <td className="px-3 py-2.5">
                      <div className="flex flex-wrap gap-2">
                        <button
                          type="button"
                          onClick={() => loadDriveShortlist(drive.id)}
                          className="rounded border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                        >
                          View Shortlist
                        </button>
                        {canManageDrives ? (
                          <button
                            type="button"
                            onClick={() => handleGenerateShortlist(drive.id)}
                            className="rounded bg-slate-900 px-2.5 py-1 text-xs font-medium text-white hover:bg-slate-800"
                          >
                            Generate Shortlist
                          </button>
                        ) : null}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </section>

      {selectedDrive ? (
        <section className="rounded-lg border border-slate-200 bg-white p-5">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="text-base font-semibold text-slate-900">
                {selectedDrive.companyName} — {selectedDrive.roleTitle} (
                {selectedDrive.totalCandidates} candidates)
              </h3>
            </div>
            <button
              type="button"
              onClick={() =>
                analyticsService.downloadDriveShortlistCsv(selectedDrive.id)
              }
              className="rounded border border-slate-300 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
            >
              Export Shortlist CSV
            </button>
          </div>

          <div className="mt-4 overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase text-slate-500">
                <tr>
                  <th className="px-3 py-2">Candidate</th>
                  <th className="px-3 py-2">Department</th>
                  <th className="px-3 py-2">Score at Eval</th>
                  <th className="px-3 py-2">Stage</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {shortlist.map((entry) => (
                  <tr key={entry.id}>
                    <td className="px-3 py-2">
                      <p className="font-medium text-slate-900">
                        {entry.studentName}
                      </p>
                      <p className="text-xs text-slate-500">
                        {entry.studentEmail}
                      </p>
                    </td>
                    <td className="px-3 py-2 text-xs text-slate-700">
                      {entry.department} · {entry.passingYear ?? "—"}
                    </td>
                    <td className="px-3 py-2 font-medium">
                      {entry.readinessScoreAtEval.toFixed(1)}%
                    </td>
                    <td className="px-3 py-2">
                      {canManageDrives || isDepartmentScoped ? (
                        <select
                          value={entry.stage}
                          onChange={(e) =>
                            handleStageUpdate(
                              selectedDrive.id,
                              entry.studentId,
                              e.target.value as ShortlistStage
                            )
                          }
                          aria-label={`Stage for ${entry.studentName}`}
                          className="rounded border border-slate-300 px-2 py-1 text-xs"
                        >
                          {!allowedStages.includes(entry.stage) ? (
                            <option value={entry.stage}>{entry.stage}</option>
                          ) : null}
                          {allowedStages.map((s) => (
                            <option key={s} value={s}>
                              {s}
                            </option>
                          ))}
                        </select>
                      ) : (
                        <span className="text-xs font-medium">
                          {entry.stage}
                        </span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      ) : null}
    </main>
  );
}
