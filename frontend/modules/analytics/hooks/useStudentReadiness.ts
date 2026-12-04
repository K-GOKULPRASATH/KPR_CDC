"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { analyticsService } from "../services/analyticsService";
import type {
  StudentDriveStatusResponse,
  StudentSelfReadinessResponse,
} from "../types/analytics.types";

export function useStudentReadiness(enabled: boolean) {
  const [readiness, setReadiness] =
    useState<StudentSelfReadinessResponse | null>(null);
  const [drives, setDrives] = useState<StudentDriveStatusResponse[]>([]);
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
    Promise.all([
      analyticsService.getMyReadiness(),
      analyticsService.getMyDrives({ page: 0, size: 20 }),
    ])
      .then(([readinessRes, drivesRes]) => {
        if (!active) return;
        setReadiness(readinessRes);
        setDrives(drivesRes.content);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        setError(
          err instanceof ApiError
            ? err.detail || err.message
            : "Unable to load placement readiness."
        );
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [enabled, reloadTick]);

  return {
    readiness,
    drives,
    isLoading: enabled && isLoading,
    error,
    refresh,
  };
}
