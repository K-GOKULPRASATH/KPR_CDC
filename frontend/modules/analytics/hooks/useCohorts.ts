"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { analyticsService } from "../services/analyticsService";
import type {
  CohortSummaryResponse,
  CreateCohortRequest,
} from "../types/analytics.types";

export function useCohorts(enabled: boolean) {
  const [cohorts, setCohorts] = useState<CohortSummaryResponse[]>([]);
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
      .listCohorts({ page: 0, size: 50 })
      .then((res) => {
        if (!active) return;
        setCohorts(res.content);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        setError(
          err instanceof ApiError
            ? err.detail || err.message
            : "Unable to load cohorts."
        );
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [enabled, reloadTick]);

  const createCohort = useCallback(
    async (payload: CreateCohortRequest) => {
      const created = await analyticsService.createCohort(payload);
      refresh();
      return created;
    },
    [refresh]
  );

  return {
    cohorts,
    isLoading: enabled && isLoading,
    error,
    refresh,
    createCohort,
  };
}
