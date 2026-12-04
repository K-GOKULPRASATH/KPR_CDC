"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { analyticsService } from "../services/analyticsService";
import type { SyncStatusResponse } from "../types/analytics.types";

export function useSyncStatus(enabled: boolean) {
  const [syncStatus, setSyncStatus] = useState<SyncStatusResponse | null>(null);
  const [isSyncing, setIsSyncing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [reloadTick, setReloadTick] = useState(0);

  const refresh = useCallback(() => {
    setReloadTick((prev) => prev + 1);
  }, []);

  useEffect(() => {
    if (!enabled) {
      return;
    }
    let active = true;
    analyticsService
      .getSyncStatus()
      .then((status) => {
        if (!active) return;
        setSyncStatus(status);
      })
      .catch((err: unknown) => {
        if (!active) return;
        setError(
          err instanceof ApiError
            ? err.detail || err.message
            : "Unable to load sync status."
        );
      });
    return () => {
      active = false;
    };
  }, [enabled, reloadTick]);

  const triggerSync = useCallback(async (force = false) => {
    setIsSyncing(true);
    setError(null);
    try {
      const updated = await analyticsService.triggerSync(force);
      setSyncStatus(updated);
      return updated;
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.detail || err.message
          : "Upstream sync failed."
      );
      return null;
    } finally {
      setIsSyncing(false);
    }
  }, []);

  return { syncStatus, isSyncing, error, refresh, triggerSync };
}
