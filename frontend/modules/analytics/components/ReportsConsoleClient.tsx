"use client";

import { useEffect, useState } from "react";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { analyticsService } from "../services/analyticsService";
import type {
  AnalyticsAuditLogResponse,
  ReadinessConfigResponse,
} from "../types/analytics.types";
import { AnalyticsNavHeader } from "./AnalyticsNavHeader";

export function ReportsConsoleClient() {
  const { user, isLoading: authLoading } = useAuth();
  const isStaffOrAdmin =
    !authLoading && (user?.role === "STAFF" || user?.role === "ADMIN");
  const canManageConfigAndAudit =
    user?.role === "ADMIN" ||
    (user?.role === "STAFF" && user.designation === "DIRECTOR_OF_PLACEMENT");

  const [configs, setConfigs] = useState<ReadinessConfigResponse[]>([]);
  const [auditLogs, setAuditLogs] = useState<AnalyticsAuditLogResponse[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [name, setName] = useState("Default Placement Readiness");
  const [department, setDepartment] = useState("ALL");
  const [aptitudeWeight, setAptitudeWeight] = useState("45");
  const [codingWeight, setCodingWeight] = useState("45");
  const [consistencyWeight, setConsistencyWeight] = useState("10");
  const [minAptitudeTests, setMinAptitudeTests] = useState("2");
  const [minCodingSolved, setMinCodingSolved] = useState("5");
  const [readyThreshold, setReadyThreshold] = useState("70");
  const [developingThreshold, setDevelopingThreshold] = useState("40");

  const [reloadTick, setReloadTick] = useState(0);

  useEffect(() => {
    if (!isStaffOrAdmin) return;
    let active = true;
    Promise.all([
      analyticsService.listReadinessConfigs(),
      canManageConfigAndAudit
        ? analyticsService.listAuditLogs({ page: 0, size: 30 })
        : Promise.resolve(null),
    ])
      .then(([cfgList, logsPage]) => {
        if (!active) return;
        setConfigs(cfgList);
        if (logsPage) {
          setAuditLogs(logsPage.content);
        }
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        setError(
          err instanceof ApiError
            ? err.detail || err.message
            : "Unable to load readiness configurations."
        );
      });
    return () => {
      active = false;
    };
  }, [isStaffOrAdmin, canManageConfigAndAudit, reloadTick]);

  async function handleSaveConfig(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setNotice(null);
    try {
      await analyticsService.upsertReadinessConfig({
        name: name.trim(),
        department: department.trim() || "ALL",
        aptitudeWeight: Number(aptitudeWeight),
        codingWeight: Number(codingWeight),
        consistencyWeight: Number(consistencyWeight),
        minAptitudeTests: Number(minAptitudeTests),
        minCodingSolved: Number(minCodingSolved),
        readyThresholdScore: Number(readyThreshold),
        developingThresholdScore: Number(developingThreshold),
      });
      setNotice("Readiness scoring configuration updated and snapshots recalculated.");
      setReloadTick((prev) => prev + 1);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.detail || err.message
          : "Unable to update readiness configuration."
      );
    }
  }

  if (authLoading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-brand-slate">Loading reports...</p>
      </main>
    );
  }

  if (!isStaffOrAdmin) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm font-medium text-brand-maroon">
          Analytics configurations and reports are restricted to Staff and Admins.
        </p>
      </main>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy print:bg-brand-white">
      <BrandHeader subtitle="Readiness Configs & Reports" />
      <main className="mx-auto w-full max-w-6xl flex-1 space-y-6 px-4 py-8 sm:px-6">
        <AnalyticsNavHeader
          title="Readiness Configs, Exports & Audit Trail"
          subtitle="Inspect active scoring weights, export DDE-safe CSV reports, and review audit logs."
          activeHref="/analytics/reports"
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

        {notice ? (
          <div
            role="status"
            className="rounded-lg border border-brand-mint bg-brand-mint-30 p-4 text-sm font-medium text-brand-navy"
          >
            {notice}
          </div>
        ) : null}

        <section className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="font-display text-lg font-bold text-brand-navy">
                Active Readiness Weight Profiles
              </h2>
              <p className="text-xs text-brand-slate">
                Weights must sum to 100.00 across aptitude, coding, and
                consistency.
              </p>
            </div>
            <button
              type="button"
              onClick={() => analyticsService.downloadReadinessCsv()}
              className="print:hidden rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-xs font-medium text-brand-navy hover:bg-brand-mist"
            >
              Download Full Readiness CSV
            </button>
          </div>

          <ul className="mt-4 divide-y divide-brand-navy-10 text-sm">
            {configs.map((cfg) => (
              <li
                key={cfg.id}
                className="flex flex-col justify-between gap-2 py-3 sm:flex-row sm:items-center"
              >
                <div>
                  <p className="font-medium text-brand-navy">
                    {cfg.name} ({cfg.department}
                    {cfg.targetPassingYear ? ` · ${cfg.targetPassingYear}` : ""})
                  </p>
                  <p className="text-xs text-brand-slate">
                    Weights: Apt {cfg.aptitudeWeight}% · Coding {cfg.codingWeight}%
                    · Consistency {cfg.consistencyWeight}%
                  </p>
                </div>
                <span className="text-xs font-medium text-brand-navy">
                  READY &ge; {cfg.readyThresholdScore} · DEVELOPING &ge;{" "}
                  {cfg.developingThresholdScore}
                </span>
              </li>
            ))}
          </ul>
        </section>

        {canManageConfigAndAudit ? (
          <>
            <section className="print:hidden rounded-lg border border-brand-navy-20 bg-brand-white p-5">
              <h2 className="font-display text-lg font-bold text-brand-navy">
                Update Scoring Profile (Director of Placement / Admin)
              </h2>
              <form
                onSubmit={handleSaveConfig}
                className="mt-4 grid gap-3 sm:grid-cols-4"
              >
                <input
                  type="text"
                  required
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Profile Name"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <input
                  type="text"
                  required
                  value={department}
                  onChange={(e) => setDepartment(e.target.value)}
                  placeholder="Department (ALL or CSE)"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <input
                  type="number"
                  value={aptitudeWeight}
                  onChange={(e) => setAptitudeWeight(e.target.value)}
                  placeholder="Aptitude Weight"
                  aria-label="Aptitude weight"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <input
                  type="number"
                  value={codingWeight}
                  onChange={(e) => setCodingWeight(e.target.value)}
                  placeholder="Coding Weight"
                  aria-label="Coding weight"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <input
                  type="number"
                  value={consistencyWeight}
                  onChange={(e) => setConsistencyWeight(e.target.value)}
                  placeholder="Consistency Weight"
                  aria-label="Consistency weight"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <input
                  type="number"
                  value={minAptitudeTests}
                  onChange={(e) => setMinAptitudeTests(e.target.value)}
                  placeholder="Min Aptitude Tests"
                  aria-label="Minimum aptitude tests"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <input
                  type="number"
                  value={minCodingSolved}
                  onChange={(e) => setMinCodingSolved(e.target.value)}
                  placeholder="Min Coding Solved"
                  aria-label="Minimum coding solved"
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
                <div className="flex gap-2">
                  <input
                    type="number"
                    value={readyThreshold}
                    onChange={(e) => setReadyThreshold(e.target.value)}
                    placeholder="Ready >="
                    aria-label="Ready threshold"
                    className="w-1/2 rounded-md border border-brand-navy-20 bg-brand-white px-2 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                  />
                  <input
                    type="number"
                    value={developingThreshold}
                    onChange={(e) => setDevelopingThreshold(e.target.value)}
                    placeholder="Dev >="
                    aria-label="Developing threshold"
                    className="w-1/2 rounded-md border border-brand-navy-20 bg-brand-white px-2 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                  />
                </div>
                <div className="sm:col-span-4">
                  <button
                    type="submit"
                    className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80"
                  >
                    Save &amp; Recalculate Snapshots
                  </button>
                </div>
              </form>
            </section>

            <section className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
              <h2 className="font-display text-lg font-bold text-brand-navy">
                Analytics Audit Trail
              </h2>
              <div className="mt-3 overflow-x-auto">
                <table className="min-w-full divide-y divide-brand-navy-20 text-left text-xs">
                  <thead className="bg-brand-mist text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                    <tr>
                      <th className="px-3 py-2">Timestamp</th>
                      <th className="px-3 py-2">Actor</th>
                      <th className="px-3 py-2">Action</th>
                      <th className="px-3 py-2">Resource</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-brand-navy-10">
                    {auditLogs.map((log) => (
                      <tr key={log.id}>
                        <td className="px-3 py-2 text-brand-slate">
                          {new Date(log.occurredAt).toLocaleString()}
                        </td>
                        <td className="px-3 py-2 font-medium text-brand-navy">
                          {log.actorEmail} ({log.actorDesignation})
                        </td>
                        <td className="px-3 py-2 text-brand-navy">{log.action}</td>
                        <td className="px-3 py-2 text-brand-slate">
                          {log.resourceType}:{log.resourceId ?? "—"}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          </>
        ) : null}
      </main>
      <BrandFooter />
    </div>
  );
}
