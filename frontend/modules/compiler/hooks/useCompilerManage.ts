"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { compilerService } from "../services/compilerService";
import type {
  AdminCodingProblemDetailResponse,
  AdminCodingProblemSummaryResponse,
  AdminSubmissionSummaryResponse,
  CreateCodingProblemRequest,
  ProblemStatus,
  UpdateCodingProblemRequest,
} from "../types/compiler.types";

export interface UseCompilerManageState {
  problems: AdminCodingProblemSummaryResponse[];
  selectedProblem: AdminCodingProblemDetailResponse | null;
  submissions: AdminSubmissionSummaryResponse[];
  statusFilter: ProblemStatus | "";
  isLoading: boolean;
  isSaving: boolean;
  error: string | null;
  successMessage: string | null;
  setStatusFilter: (status: ProblemStatus | "") => void;
  refresh: () => void;
  selectProblem: (problemId: string) => Promise<void>;
  clearSelection: () => void;
  createProblem: (payload: CreateCodingProblemRequest) => Promise<void>;
  updateProblem: (
    problemId: string,
    payload: UpdateCodingProblemRequest
  ) => Promise<void>;
  publishProblem: (problemId: string) => Promise<void>;
  archiveProblem: (problemId: string) => Promise<void>;
}

export function useCompilerManage(enabled = true): UseCompilerManageState {
  const [problems, setProblems] = useState<AdminCodingProblemSummaryResponse[]>(
    []
  );
  const [selectedProblem, setSelectedProblem] =
    useState<AdminCodingProblemDetailResponse | null>(null);
  const [submissions, setSubmissions] = useState<
    AdminSubmissionSummaryResponse[]
  >([]);
  const [statusFilter, setStatusFilterState] = useState<ProblemStatus | "">(
    ""
  );
  const [isLoading, setIsLoading] = useState(enabled);
  const [isSaving, setIsSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [reloadTick, setReloadTick] = useState(0);

  const setStatusFilter = useCallback((status: ProblemStatus | "") => {
    setIsLoading(true);
    setStatusFilterState(status);
  }, []);

  const refresh = useCallback(() => {
    setIsLoading(true);
    setReloadTick((prev) => prev + 1);
  }, []);

  useEffect(() => {
    if (!enabled) {
      return;
    }

    let active = true;
    compilerService
      .listAdminProblems({
        status: statusFilter || undefined,
        page: 0,
        size: 50,
      })
      .then((res) => {
        if (!active) return;
        setProblems(res.content);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Unable to load coding problem management console.");
        }
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [enabled, statusFilter, reloadTick]);

  const selectProblem = useCallback(async (problemId: string) => {
    setIsSaving(true);
    setError(null);
    setSuccessMessage(null);
    try {
      const [detail, subPage] = await Promise.all([
        compilerService.getAdminProblem(problemId),
        compilerService.listAdminProblemSubmissions(problemId, {
          page: 0,
          size: 30,
        }),
      ]);
      setSelectedProblem(detail);
      setSubmissions(subPage.content);
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        setError(err.detail || err.message);
      } else {
        setError("Failed to inspect coding problem.");
      }
    } finally {
      setIsSaving(false);
    }
  }, []);

  const clearSelection = useCallback(() => {
    setSelectedProblem(null);
    setSubmissions([]);
    setSuccessMessage(null);
    setError(null);
  }, []);

  const createProblem = useCallback(
    async (payload: CreateCodingProblemRequest) => {
      setIsSaving(true);
      setError(null);
      setSuccessMessage(null);
      try {
        const created = await compilerService.createProblem(payload);
        setSelectedProblem(created);
        setSubmissions([]);
        setSuccessMessage(`Draft problem "${created.title}" created.`);
        refresh();
      } catch (err: unknown) {
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Failed to create coding problem.");
        }
      } finally {
        setIsSaving(false);
      }
    },
    [refresh]
  );

  const updateProblem = useCallback(
    async (problemId: string, payload: UpdateCodingProblemRequest) => {
      setIsSaving(true);
      setError(null);
      setSuccessMessage(null);
      try {
        const updated = await compilerService.updateProblem(problemId, payload);
        setSelectedProblem(updated);
        setSuccessMessage(`Saved updates to "${updated.title}".`);
        refresh();
      } catch (err: unknown) {
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Failed to update coding problem.");
        }
      } finally {
        setIsSaving(false);
      }
    },
    [refresh]
  );

  const publishProblem = useCallback(
    async (problemId: string) => {
      setIsSaving(true);
      setError(null);
      setSuccessMessage(null);
      try {
        const published = await compilerService.publishProblem(problemId);
        setSelectedProblem(published);
        setSuccessMessage(`Published "${published.title}" to eligible cohorts.`);
        refresh();
      } catch (err: unknown) {
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Failed to publish coding problem.");
        }
      } finally {
        setIsSaving(false);
      }
    },
    [refresh]
  );

  const archiveProblem = useCallback(
    async (problemId: string) => {
      setIsSaving(true);
      setError(null);
      setSuccessMessage(null);
      try {
        const archived = await compilerService.archiveProblem(problemId);
        setSelectedProblem(archived);
        setSuccessMessage(`Archived "${archived.title}".`);
        refresh();
      } catch (err: unknown) {
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Failed to archive coding problem.");
        }
      } finally {
        setIsSaving(false);
      }
    },
    [refresh]
  );

  return {
    problems,
    selectedProblem,
    submissions,
    statusFilter,
    isLoading: enabled && isLoading,
    isSaving,
    error,
    successMessage,
    setStatusFilter,
    refresh,
    selectProblem,
    clearSelection,
    createProblem,
    updateProblem,
    publishProblem,
    archiveProblem,
  };
}
