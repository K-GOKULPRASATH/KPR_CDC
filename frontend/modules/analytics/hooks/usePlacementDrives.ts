"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { analyticsService } from "../services/analyticsService";
import type {
  CreatePlacementDriveRequest,
  PlacementDriveSummaryResponse,
} from "../types/analytics.types";

export function usePlacementDrives(enabled: boolean) {
  const [drives, setDrives] = useState<PlacementDriveSummaryResponse[]>([]);
  const [isLoading, setIsLoading] = useState(enabled);
  const [error, setError] = useState<string | null>(null);
  const [reloadTick, setReloadTick] = useState(0);

  const refresh = useCallback(() => {
    setIsLoading(true);
    setReloadTick((prev) => prev + 1);
  }, []);

  useEffect(() => {
    if (!enabled) {
      return;
    }
    let active = true;
    analyticsService
      .listDrives({ page: 0, size: 50 })
      .then((res) => {
        if (!active) return;
        setDrives(res.content);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        setError(
          err instanceof ApiError
            ? err.detail || err.message
            : "Unable to load placement drives."
        );
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [enabled, reloadTick]);

  const createDrive = useCallback(
    async (payload: CreatePlacementDriveRequest) => {
      const created = await analyticsService.createDrive(payload);
      refresh();
      return created;
    },
    [refresh]
  );

  return {
    drives,
    isLoading: enabled && isLoading,
    error,
    refresh,
    createDrive,
  };
}
