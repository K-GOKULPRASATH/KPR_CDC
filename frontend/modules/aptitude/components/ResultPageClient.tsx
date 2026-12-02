"use client";

import { useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { ApiError } from "@/modules/auth/types/auth.types";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { aptitudeService } from "@/modules/aptitude/services/aptitudeService";
import { AttemptResultView } from "@/modules/aptitude/components/AttemptResultView";
import type { AttemptResultResponse } from "@/modules/aptitude/types/aptitude.types";

interface ResultPageClientProps {
  testId: string;
}

export function ResultPageClient({ testId }: ResultPageClientProps) {
  const searchParams = useSearchParams();
  const queryAttemptId = searchParams.get("attemptId");

  const [result, setResult] = useState<AttemptResultResponse | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      try {
        let resolvedAttemptId = queryAttemptId;
        if (!resolvedAttemptId) {
          const detail = await aptitudeService.getTestDetail(testId);
          resolvedAttemptId = detail.attemptId;
        }
        if (!resolvedAttemptId) {
          throw new Error("No submitted attempt found for this assessment.");
        }
        const fetched =
          await aptitudeService.getAttemptResult(resolvedAttemptId);
        if (!cancelled) {
          setResult(fetched);
          setErrorMessage(null);
        }
      } catch (error) {
        if (!cancelled) {
          setErrorMessage(
            error instanceof ApiError
              ? error.detail
              : error instanceof Error
                ? error.message
                : "Unable to load assessment result."
          );
        }
      } finally {
        if (!cancelled) {
          setIsLoading(false);
        }
      }
    }

    void load();

    return () => {
      cancelled = true;
    };
  }, [queryAttemptId, testId]);

  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <div className="mx-auto flex max-w-2xl items-center gap-3 rounded-lg border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs">
          <SpinnerIcon />
          <span>Loading assessment result...</span>
        </div>
      </div>
    );
  }

  if (errorMessage || !result) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <div className="mx-auto max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          <h1 className="text-base font-semibold text-slate-900">
            Result Unavailable
          </h1>
          <p className="mt-2 text-sm text-red-700">
            {errorMessage ?? "Unable to load result."}
          </p>
          <Link
            href="/aptitude"
            className="mt-4 inline-flex rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            Back to Assessments
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 px-6 py-12">
      <AttemptResultView result={result} />
    </div>
  );
}
