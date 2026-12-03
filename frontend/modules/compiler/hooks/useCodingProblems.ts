"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { compilerService } from "../services/compilerService";
import type {
  ProblemDifficulty,
  StudentCodingProblemSummaryResponse,
} from "../types/compiler.types";

export interface UseCodingProblemsState {
  problems: StudentCodingProblemSummaryResponse[];
  difficulty: ProblemDifficulty | "";
  search: string;
  page: number;
  totalPages: number;
  totalElements: number;
  isLoading: boolean;
  error: string | null;
  setDifficulty: (difficulty: ProblemDifficulty | "") => void;
  setSearch: (search: string) => void;
  setPage: (page: number) => void;
  refresh: () => void;
}

export function useCodingProblems(enabled = true): UseCodingProblemsState {
  const [problems, setProblems] = useState<StudentCodingProblemSummaryResponse[]>(
    []
  );
  const [difficulty, setDifficultyState] = useState<ProblemDifficulty | "">("");
  const [search, setSearchState] = useState("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [isLoading, setIsLoading] = useState(enabled);
  const [error, setError] = useState<string | null>(null);
  const [reloadTick, setReloadTick] = useState(0);

  const setDifficulty = useCallback((next: ProblemDifficulty | "") => {
    setIsLoading(true);
    setDifficultyState(next);
    setPage(0);
  }, []);

  const setSearch = useCallback((next: string) => {
    setIsLoading(true);
    setSearchState(next);
    setPage(0);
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
      .listStudentProblems({
        difficulty: difficulty || undefined,
        search: search.trim() || undefined,
        page,
        size: 20,
      })
      .then((res) => {
        if (!active) return;
        setProblems(res.content);
        setTotalPages(res.totalPages);
        setTotalElements(res.totalElements);
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Unable to load eligible coding problems.");
        }
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [enabled, difficulty, search, page, reloadTick]);

  return {
    problems,
    difficulty,
    search,
    page,
    totalPages,
    totalElements,
    isLoading: enabled && isLoading,
    error,
    setDifficulty,
    setSearch,
    setPage: useCallback((nextPage: number) => {
      setIsLoading(true);
      setPage(nextPage);
    }, []),
    refresh,
  };
}
