"use client";

import type { DataFreshnessDto } from "../types/analytics.types";

const STATUS_BADGE: Record<string, string> = {
  SUCCEEDED: "border-emerald-200 bg-emerald-50 text-emerald-800",
  PARTIAL: "border-amber-200 bg-amber-50 text-amber-800",
  FAILED: "border-rose-200 bg-rose-50 text-rose-800",
  RUNNING: "border-sky-200 bg-sky-50 text-sky-800",
  NEVER_RUN: "border-slate-200 bg-slate-100 text-slate-700",
};

function formatDateTime(value: string | null): string {
  if (!value) {
    return "Never synced";
  }
  const parsed = new Date(value);
  return Number.isNaN(parsed.getTime()) ? value : parsed.toLocaleString();
}

export function DataFreshnessBanner({
  freshness,
  canTriggerSync = false,
  isSyncing = false,
  syncError = null,
  onTriggerSync,
}: {
  freshness: DataFreshnessDto | null;
  canTriggerSync?: boolean;
  isSyncing?: boolean;
  syncError?: string | null;
  onTriggerSync?: () => void;
}) {
  if (!freshness) {
    return null;
  }

  return (
    <section
      aria-label="Upstream data freshness"
      className={`rounded-lg border p-4 text-sm ${
        freshness.stale
          ? "border-amber-200 bg-amber-50 text-amber-950"
          : "border-slate-200 bg-white text-slate-800"
      }`}
    >
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div>
          <p className="font-medium">
            {freshness.stale
              ? "Snapshot cache is stale or uninitialized."
              : "Snapshot cache is up to date."}{" "}
            <span className="font-normal text-slate-600">
              Last completed sync: {formatDateTime(freshness.lastSyncedAt)}
            </span>
          </p>
          <div className="mt-2 flex flex-wrap gap-2">
            {freshness.sources.map((src) => (
              <span
                key={src.source}
                title={src.lastErrorMessage ?? undefined}
                className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium ${
                  STATUS_BADGE[src.status] ?? STATUS_BADGE.NEVER_RUN
                }`}
              >
                <span>{src.source}</span>
                <span>•</span>
                <span>{src.status}</span>
                <span>({src.totalRecordsSynced})</span>
              </span>
            ))}
          </div>
          {syncError ? (
            <p role="alert" className="mt-2 text-xs font-medium text-rose-700">
              {syncError}
            </p>
          ) : null}
        </div>

        {canTriggerSync && onTriggerSync ? (
          <button
            type="button"
            onClick={onTriggerSync}
            disabled={isSyncing}
            className="print:hidden shrink-0 rounded-md bg-slate-900 px-3.5 py-2 text-xs font-medium text-white hover:bg-slate-800 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {isSyncing ? "Syncing Upstream Feeds..." : "Sync Upstream Data"}
          </button>
        ) : null}
      </div>
    </section>
  );
}
