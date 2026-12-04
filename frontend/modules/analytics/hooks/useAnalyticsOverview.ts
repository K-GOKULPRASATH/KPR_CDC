"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { analyticsService } from "../services/analyticsService";
import type {
  AnalyticsOverviewResponse,
  ReadinessBand,
  StudentReadinessSummaryResponse,
} from "../types/analytics.types";

export function useAnalyticsOverview(enabled: boolean) {
  const [department, setDepartmentState] = useState<string>("");
  const [passingYear, setPassingYearState] = useState<string>("");
  const [readinessBand, setReadinessBandState] = useState<ReadinessBand | "">(
    ""
  );
  const [search, setSearchState] = useState<string>("");
  const [page, setPageState] = useState<number>(0);
  const [reloadTick, setReloadTick] = useState<number>(0);

  const [overview, setOverview] = useState<AnalyticsOverviewResponse | null>(
    null
  );
  const [students, setStudents] = useState<StudentReadinessSummaryResponse[]>(
    []
  );
  const [totalPages, setTotalPages] = useState<number>(0);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [isLoading, setIsLoading] = useState(enabled);
  const [error, setError] = useState<string | null>(null);

  const parsedYear =
    passingYear.trim() !== "" && !Number.isNaN(Number(passingYear))
      ? Number(passingYear)
      : undefined;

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
      analyticsService.getOverview({
        department: department.trim() || undefined,
        passingYear: parsedYear,
      }),
      analyticsService.listStudents({
        department: department.trim() || undefined,
        passingYear: parsedYear,
        readinessBand: readinessBand || undefined,
        search: search.trim() || undefined,
        page,
        size: 15,
      }),
    ])
      .then(([overviewRes, studentsRes]) => {
        if (!active) return;
        setOverview(overviewRes);
        setStudents(studentsRes.content);
        setTotalPages(studentsRes.totalPages);
        setTotalElements(studentsRes.totalElements);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        setError(
          err instanceof ApiError
            ? err.detail || err.message
            : "Unable to load placement analytics overview."
        );
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [enabled, department, parsedYear, readinessBand, search, page, reloadTick]);

  return {
    department,
    setDepartment: useCallback((val: string) => {
      setIsLoading(true);
      setPageState(0);
      setDepartmentState(val);
    }, []),
    passingYear,
    setPassingYear: useCallback((val: string) => {
      setIsLoading(true);
      setPageState(0);
      setPassingYearState(val);
    }, []),
    readinessBand,
    setReadinessBand: useCallback((val: ReadinessBand | "") => {
      setIsLoading(true);
      setPageState(0);
      setReadinessBandState(val);
    }, []),
    search,
    setSearch: useCallback((val: string) => {
      setIsLoading(true);
      setPageState(0);
      setSearchState(val);
    }, []),
    page,
    setPage: useCallback((nextPage: number) => {
      setIsLoading(true);
      setPageState(nextPage);
    }, []),
    overview,
    students,
    totalPages,
    totalElements,
    isLoading: enabled && isLoading,
    error,
    refresh,
  };
}
