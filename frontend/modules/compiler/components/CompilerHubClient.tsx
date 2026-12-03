"use client";

import Link from "next/link";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { useCodingProblems } from "../hooks/useCodingProblems";
import type { ProblemDifficulty } from "../types/compiler.types";

const DIFFICULTY_STYLES: Record<ProblemDifficulty, string> = {
  EASY: "border-emerald-200 bg-emerald-50 text-emerald-800",
  MEDIUM: "border-amber-200 bg-amber-50 text-amber-800",
  HARD: "border-rose-200 bg-rose-50 text-rose-800",
};

export function CompilerHubClient() {
  const { user, isLoading: authLoading } = useAuth();
  const isStaffOrAdmin =
    user?.role === "STAFF" || user?.role === "ADMIN";
  const isStudent = !authLoading && user?.role === "STUDENT";

  const {
    problems,
    difficulty,
    search,
    page,
    totalPages,
    totalElements,
    isLoading,
    error,
    setDifficulty,
    setSearch,
    setPage,
    refresh,
  } = useCodingProblems(isStudent);

  if (authLoading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-slate-600">Loading workspace...</p>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl space-y-6 px-4 py-8 sm:px-6">
      <header className="flex flex-col justify-between gap-4 border-b border-slate-200 pb-5 sm:flex-row sm:items-center">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Coding Practice &amp; Sandbox
          </p>
          <h1 className="mt-1 text-2xl font-semibold text-slate-900">
            Coding Problem Catalog
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Solve cohort-assigned algorithmic challenges in Java, C++, Python, or
            JavaScript with automated test grading.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <Link
            href="/dashboard"
            className="rounded-md border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            Back to Dashboard
          </Link>
          {isStaffOrAdmin ? (
            <Link
              href="/compiler/manage"
              className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
            >
              Manage Coding Problems
            </Link>
          ) : null}
        </div>
      </header>

      {isStaffOrAdmin ? (
        <section className="rounded-lg border border-slate-200 bg-slate-50 p-4 text-sm text-slate-700">
          <p className="font-medium text-slate-900">
            Staff &amp; Placement Management View
          </p>
          <p className="mt-1">
            Use the{" "}
            <Link
              href="/compiler/manage"
              className="font-semibold text-slate-900 underline"
            >
              Problem Authoring Console
            </Link>{" "}
            to draft coding problems, attach hidden test cases, publish to
            specific graduating batches, and inspect student submissions.
          </p>
        </section>
      ) : null}

      {!isStaffOrAdmin ? (
        <>
          <section className="flex flex-col gap-3 rounded-lg border border-slate-200 bg-white p-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex flex-1 flex-col gap-3 sm:flex-row sm:items-center">
              <div className="flex-1">
                <label htmlFor="compiler-search" className="sr-only">
                  Search problems by title
                </label>
                <input
                  id="compiler-search"
                  type="search"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Search problems by title..."
                  className="w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 focus:border-slate-500 focus:outline-none"
                />
              </div>

              <div>
                <label htmlFor="compiler-difficulty" className="sr-only">
                  Filter by difficulty
                </label>
                <select
                  id="compiler-difficulty"
                  value={difficulty}
                  onChange={(e) =>
                    setDifficulty(e.target.value as ProblemDifficulty | "")
                  }
                  className="rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-slate-500 focus:outline-none"
                >
                  <option value="">All Difficulties</option>
                  <option value="EASY">Easy</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HARD">Hard</option>
                </select>
              </div>
            </div>

            <div className="flex items-center gap-3 text-xs text-slate-500">
              <span>{totalElements} problem(s)</span>
              <button
                type="button"
                onClick={refresh}
                className="rounded border border-slate-300 bg-white px-2.5 py-1.5 font-medium text-slate-700 hover:bg-slate-50"
              >
                Refresh
              </button>
            </div>
          </section>

          {error ? (
            <div
              role="alert"
              className="rounded-md border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
            >
              {error}
            </div>
          ) : null}

          {isLoading ? (
            <div className="rounded-lg border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
              Loading eligible coding challenges...
            </div>
          ) : problems.length === 0 ? (
            <div className="rounded-lg border border-slate-200 bg-white p-8 text-center text-sm text-slate-600">
              No published coding problems match your department, passing year,
              or current filter criteria yet.
            </div>
          ) : (
            <div className="overflow-hidden rounded-lg border border-slate-200 bg-white">
              <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-600">
                  <tr>
                    <th className="px-4 py-3">Problem</th>
                    <th className="px-4 py-3">Difficulty</th>
                    <th className="px-4 py-3">Cohort</th>
                    <th className="px-4 py-3">Languages</th>
                    <th className="px-4 py-3 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200">
                  {problems.map((problem) => (
                    <tr key={problem.id} className="hover:bg-slate-50">
                      <td className="px-4 py-3">
                        <p className="font-medium text-slate-900">
                          {problem.title}
                        </p>
                        <p className="text-xs text-slate-500">
                          {problem.timeLimitMs} ms · {problem.memoryLimitMb} MB
                        </p>
                      </td>
                      <td className="px-4 py-3">
                        <span
                          className={`inline-flex rounded border px-2 py-0.5 text-xs font-medium ${DIFFICULTY_STYLES[problem.difficulty]}`}
                        >
                          {problem.difficulty}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-slate-700">
                        {problem.department}
                        {problem.targetPassingYear
                          ? ` (${problem.targetPassingYear})`
                          : ""}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-600">
                        {problem.allowedLanguages.join(", ")}
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Link
                          href={`/compiler/${problem.id}`}
                          className="inline-flex rounded-md bg-slate-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-slate-800"
                        >
                          Solve Problem
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {totalPages > 1 ? (
            <div className="flex items-center justify-between text-sm text-slate-600">
              <span>
                Page {page + 1} of {totalPages}
              </span>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={page === 0}
                  onClick={() => setPage(page - 1)}
                  className="rounded border border-slate-300 bg-white px-3 py-1 disabled:opacity-50"
                >
                  Previous
                </button>
                <button
                  type="button"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage(page + 1)}
                  className="rounded border border-slate-300 bg-white px-3 py-1 disabled:opacity-50"
                >
                  Next
                </button>
              </div>
            </div>
          ) : null}
        </>
      ) : null}
    </main>
  );
}
