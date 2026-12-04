"use client";

import type { DataFreshnessDto } from "../types/analytics.types";

const STATUS_BADGE: Record<string, string> = {
  SUCCEEDED: "border-brand-mint bg-brand-mint-30 text-brand-navy",
  PARTIAL: "border-brand-earth-brown/30 bg-brand-earth-brown-15 text-brand-navy",
  FAILED: "border-brand-maroon/40 bg-brand-maroon-15 text-brand-navy",
  RUNNING: "border-brand-deep-teal/30 bg-brand-deep-teal-15 text-brand-navy",
  NEVER_RUN: "border-brand-navy-20 bg-brand-mist text-brand-slate",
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
          ? "border-brand-earth-brown/30 bg-brand-earth-brown-15 text-brand-navy"
          : "border-brand-navy-20 bg-brand-white text-brand-navy"
      }`}
    >
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div>
          <p className="font-medium">
            {freshness.stale
              ? "Snapshot cache is stale or uninitialized."
              : "Snapshot cache is up to date."}{" "}
            <span className="font-normal text-brand-slate">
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
            <p role="alert" className="mt-2 text-xs font-medium text-brand-maroon">
              {syncError}
            </p>
          ) : null}
        </div>

        {canTriggerSync && onTriggerSync ? (
          <button
            type="button"
            onClick={onTriggerSync}
            disabled={isSyncing}
            className="print:hidden shrink-0 rounded-md bg-brand-navy px-3.5 py-2 text-xs font-medium text-brand-white hover:bg-brand-navy-80 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {isSyncing ? "Syncing Upstream Feeds..." : "Sync Upstream Data"}
          </button>
        ) : null}
      </div>
    </section>
  );
}
