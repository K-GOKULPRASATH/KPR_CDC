"use client";

import Link from "next/link";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { useCodingProblems } from "../hooks/useCodingProblems";
import type { ProblemDifficulty } from "../types/compiler.types";

const DIFFICULTY_STYLES: Record<ProblemDifficulty, string> = {
  EASY: "border-brand-mint bg-brand-mint-30 text-brand-navy",
  MEDIUM: "border-brand-earth-brown/30 bg-brand-earth-brown-15 text-brand-navy",
  HARD: "border-brand-maroon/40 bg-brand-maroon-15 text-brand-navy",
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
        <p className="text-sm text-brand-slate">Loading workspace...</p>
      </main>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Coding Practice & Sandbox">
        <div className="flex flex-wrap items-center gap-3">
          <Link
            href="/dashboard"
            className="rounded-md border border-brand-foil-silver/60 px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
          >
            Back to Dashboard
          </Link>
          {isStaffOrAdmin ? (
            <Link
              href="/compiler/manage"
              className="rounded-md bg-brand-deep-teal px-3.5 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
            >
              Manage Coding Problems
            </Link>
          ) : null}
        </div>
      </BrandHeader>

      <main className="mx-auto w-full max-w-6xl flex-1 space-y-6 px-4 py-8 sm:px-6">
        <div className="border-b border-brand-navy-20 pb-5">
          <p className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-deep-teal">
            Coding Practice &amp; Sandbox
          </p>
          <h1 className="mt-1 font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
            Coding Problem Catalog
          </h1>
          <p className="mt-1 text-sm text-brand-slate">
            Solve cohort-assigned algorithmic challenges in Java, C++, Python, or
            JavaScript with automated test grading.
          </p>
        </div>

        {isStaffOrAdmin ? (
          <section className="rounded-lg border border-brand-navy-20 border-l-4 border-l-brand-navy bg-brand-white p-4 text-sm text-brand-slate">
            <p className="font-medium text-brand-navy">
              Staff &amp; Placement Management View
            </p>
            <p className="mt-1">
              Use the{" "}
              <Link
                href="/compiler/manage"
                className="font-semibold text-brand-deep-teal underline"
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
            <section className="flex flex-col gap-3 rounded-lg border border-brand-navy-20 bg-brand-white p-4 sm:flex-row sm:items-center sm:justify-between">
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
                    className="w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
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
                    className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                  >
                    <option value="">All Difficulties</option>
                    <option value="EASY">Easy</option>
                    <option value="MEDIUM">Medium</option>
                    <option value="HARD">Hard</option>
                  </select>
                </div>
              </div>

              <div className="flex items-center gap-3 text-xs text-brand-slate">
                <span>{totalElements} problem(s)</span>
                <button
                  type="button"
                  onClick={refresh}
                  className="rounded border border-brand-navy-20 bg-brand-white px-2.5 py-1.5 font-medium text-brand-navy hover:bg-brand-mist"
                >
                  Refresh
                </button>
              </div>
            </section>

            {error ? (
              <div
                role="alert"
                className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-4 py-3 text-sm font-medium text-brand-navy"
              >
                {error}
              </div>
            ) : null}

            {isLoading ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-8 text-center text-sm text-brand-slate">
                Loading eligible coding challenges...
              </div>
            ) : problems.length === 0 ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-8 text-center text-sm text-brand-slate">
                No published coding problems match your department, passing year,
                or current filter criteria yet.
              </div>
            ) : (
              <div className="overflow-hidden rounded-lg border border-brand-navy-20 bg-brand-white">
                <table className="min-w-full divide-y divide-brand-navy-20 text-left text-sm">
                  <thead className="bg-brand-mist text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                    <tr>
                      <th className="px-4 py-3">Problem</th>
                      <th className="px-4 py-3">Difficulty</th>
                      <th className="px-4 py-3">Cohort</th>
                      <th className="px-4 py-3">Languages</th>
                      <th className="px-4 py-3 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-brand-navy-10">
                    {problems.map((problem) => (
                      <tr key={problem.id} className="hover:bg-brand-mist/60">
                        <td className="px-4 py-3">
                          <p className="font-medium text-brand-navy">
                            {problem.title}
                          </p>
                          <p className="text-xs text-brand-slate">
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
                        <td className="px-4 py-3 text-brand-navy">
                          {problem.department}
                          {problem.targetPassingYear
                            ? ` (${problem.targetPassingYear})`
                            : ""}
                        </td>
                        <td className="px-4 py-3 text-xs text-brand-slate">
                          {problem.allowedLanguages.join(", ")}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <Link
                            href={`/compiler/${problem.id}`}
                            className="inline-flex rounded-md bg-brand-deep-teal px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy"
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
              <div className="flex items-center justify-between text-sm text-brand-slate">
                <span>
                  Page {page + 1} of {totalPages}
                </span>
                <div className="flex gap-2">
                  <button
                    type="button"
                    disabled={page === 0}
                    onClick={() => setPage(page - 1)}
                    className="rounded border border-brand-navy-20 bg-brand-white px-3 py-1 text-brand-navy disabled:opacity-50"
                  >
                    Previous
                  </button>
                  <button
                    type="button"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage(page + 1)}
                    className="rounded border border-brand-navy-20 bg-brand-white px-3 py-1 text-brand-navy disabled:opacity-50"
                  >
                    Next
                  </button>
                </div>
              </div>
            ) : null}
          </>
        ) : null}
      </main>

      <BrandFooter />
    </div>
  );
}
