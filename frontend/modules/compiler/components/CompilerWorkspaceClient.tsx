"use client";

import Link from "next/link";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
import { useCodeWorkspace } from "../hooks/useCodeWorkspace";
import type {
  ProgrammingLanguage,
  SubmissionVerdict,
} from "../types/compiler.types";
import { CodeEditor } from "./CodeEditor";

const LANGUAGE_LABELS: Record<ProgrammingLanguage, string> = {
  JAVA: "Java 21",
  CPP: "C++17 (g++)",
  PYTHON: "Python 3",
  JAVASCRIPT: "JavaScript (Node)",
};

const VERDICT_STYLES: Record<SubmissionVerdict, string> = {
  ACCEPTED: "border-brand-mint bg-brand-mint-30 text-brand-navy",
  WRONG_ANSWER: "border-brand-maroon/40 bg-brand-maroon-15 text-brand-navy",
  TIME_LIMIT_EXCEEDED: "border-brand-earth-brown/30 bg-brand-earth-brown-15 text-brand-navy",
  COMPILATION_ERROR: "border-brand-maroon/40 bg-brand-maroon-15 text-brand-navy",
  RUNTIME_ERROR: "border-brand-maroon/40 bg-brand-maroon-15 text-brand-navy",
};

interface CompilerWorkspaceClientProps {
  problemId: string;
}

export function CompilerWorkspaceClient({
  problemId,
}: CompilerWorkspaceClientProps) {
  const {
    problem,
    language,
    code,
    customStdin,
    runResult,
    latestSubmission,
    submissions,
    isLoading,
    isRunning,
    isSubmitting,
    error,
    actionError,
    selectLanguage,
    setCode,
    setCustomStdin,
    resetStarterCode,
    runCode,
    submitCode,
    inspectSubmission,
  } = useCodeWorkspace(problemId);

  if (isLoading) {
    return (
      <main className="mx-auto max-w-7xl px-4 py-8 sm:px-6">
        <p className="text-sm text-brand-slate">
          Loading problem statement and editor...
        </p>
      </main>
    );
  }

  if (error || !problem) {
    return (
      <main className="mx-auto max-w-4xl space-y-4 px-4 py-8 sm:px-6">
        <div
          role="alert"
          className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 p-4 text-sm font-medium text-brand-navy"
        >
          {error || "Problem could not be loaded."}
        </div>
        <Link
          href="/compiler"
          className="inline-block rounded-md border border-brand-navy-20 bg-brand-white px-4 py-2 text-sm font-medium text-brand-navy"
        >
          Back to Problem Catalog
        </Link>
      </main>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Coding Sandbox" maxWidthClass="max-w-7xl">
        <Link
          href="/compiler"
          className="rounded-md border border-brand-foil-silver/60 px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
        >
          Coding Catalog
        </Link>
      </BrandHeader>

      <main className="mx-auto w-full max-w-7xl flex-1 space-y-6 px-4 py-6 sm:px-6">
        <header className="flex flex-col justify-between gap-4 border-b border-brand-navy-20 pb-4 sm:flex-row sm:items-center">
          <div>
            <div className="flex items-center gap-2 text-xs text-brand-slate">
              <Link href="/compiler" className="text-brand-deep-teal hover:underline">
                Coding Catalog
              </Link>
              <span>/</span>
              <span>{problem.slug}</span>
            </div>
            <h1 className="mt-1 font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
              {problem.title}
            </h1>
            <p className="mt-1 text-xs text-brand-slate">
              Difficulty: {problem.difficulty} · Cohort: {problem.department}
              {problem.targetPassingYear ? ` (${problem.targetPassingYear})` : ""} ·
              Limits: {problem.timeLimitMs} ms / {problem.memoryLimitMb} MB
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <label htmlFor="language-select" className="text-xs font-medium text-brand-navy">
              Language:
            </label>
            <select
              id="language-select"
              value={language}
              onChange={(e) =>
                selectLanguage(e.target.value as ProgrammingLanguage)
              }
              disabled={isRunning || isSubmitting}
              className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-sm font-medium text-brand-navy focus:border-brand-deep-teal focus:outline-none"
            >
              {problem.allowedLanguages.map((lang) => (
                <option key={lang} value={lang}>
                  {LANGUAGE_LABELS[lang]}
                </option>
              ))}
            </select>

            <button
              type="button"
              onClick={runCode}
              disabled={isRunning || isSubmitting}
              className="rounded-md border border-brand-navy-20 bg-brand-white px-4 py-1.5 text-sm font-medium text-brand-navy hover:bg-brand-mist disabled:opacity-50"
            >
              {isRunning ? "Running..." : "Run Sample"}
            </button>

            <button
              type="button"
              onClick={submitCode}
              disabled={isRunning || isSubmitting}
              className="rounded-md bg-brand-deep-teal px-4 py-1.5 text-sm font-medium text-brand-white hover:bg-brand-navy disabled:opacity-50"
            >
              {isSubmitting ? "Grading..." : "Submit Solution"}
            </button>
          </div>
        </header>

        {actionError ? (
          <div
            role="alert"
            className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-4 py-3 text-sm font-medium text-brand-navy"
          >
            {actionError}
          </div>
        ) : null}

        <div className="grid gap-6 lg:grid-cols-12">
          <section className="space-y-5 lg:col-span-5">
            <article className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
              <h2 className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                Problem Statement
              </h2>
              <div className="mt-3 whitespace-pre-wrap text-sm leading-6 text-brand-navy">
                {problem.statement}
              </div>
            </article>

            <article className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
              <h2 className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                Sample Test Cases
              </h2>
              <div className="mt-3 space-y-4">
                {problem.sampleTestCases.map((sample, idx) => (
                  <div
                    key={sample.id}
                    className="rounded-md border border-brand-navy-20 bg-brand-mist p-3 text-xs"
                  >
                    <p className="font-semibold text-brand-navy">
                      Sample Case #{idx + 1}
                    </p>
                    <div className="mt-2 grid gap-2 sm:grid-cols-2">
                      <div>
                        <p className="font-medium text-brand-slate">Input (stdin)</p>
                        <pre className="mt-1 overflow-x-auto rounded border border-brand-navy-20 bg-brand-white p-2 font-mono text-brand-navy">
                          {sample.stdinInput}
                        </pre>
                      </div>
                      <div>
                        <p className="font-medium text-brand-slate">
                          Expected Output
                        </p>
                        <pre className="mt-1 overflow-x-auto rounded border border-brand-navy-20 bg-brand-white p-2 font-mono text-brand-navy">
                          {sample.expectedOutput}
                        </pre>
                      </div>
                    </div>
                    {sample.explanation ? (
                      <p className="mt-2 text-brand-slate">{sample.explanation}</p>
                    ) : null}
                  </div>
                ))}
              </div>
            </article>

            <article className="rounded-lg border border-brand-navy-20 bg-brand-white p-5">
              <h2 className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                Your Recent Submissions
              </h2>
              {submissions.length === 0 ? (
                <p className="mt-2 text-xs text-brand-slate">
                  No graded submissions yet for this problem.
                </p>
              ) : (
                <ul className="mt-3 divide-y divide-brand-navy-10 text-xs">
                  {submissions.map((item) => (
                    <li
                      key={item.id}
                      className="flex items-center justify-between py-2"
                    >
                      <div>
                        <span
                          className={`inline-flex rounded border px-2 py-0.5 font-medium ${VERDICT_STYLES[item.verdict]}`}
                        >
                          {item.verdict}
                        </span>
                        <span className="ml-2 text-brand-slate">
                          {item.passedCases}/{item.totalCases} passed (
                          {item.scorePercentage}%) · {item.language}
                        </span>
                      </div>
                      <button
                        type="button"
                        onClick={() => inspectSubmission(item.id)}
                        className="font-medium text-brand-deep-teal underline"
                      >
                        Inspect
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </article>
          </section>

          <section className="space-y-4 lg:col-span-7">
            <CodeEditor
              value={code}
              onChange={setCode}
              languageLabel={LANGUAGE_LABELS[language]}
              disabled={isRunning || isSubmitting}
              onReset={resetStarterCode}
            />

            <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-4">
              <label
                htmlFor="custom-stdin"
                className="block text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate"
              >
                Custom Input (stdin for &quot;Run Sample&quot;)
              </label>
              <textarea
                id="custom-stdin"
                rows={3}
                value={customStdin}
                onChange={(e) => setCustomStdin(e.target.value)}
                className="mt-2 w-full rounded-md border border-brand-navy-20 bg-brand-mist p-2.5 font-mono text-xs text-brand-navy focus:border-brand-deep-teal focus:outline-none"
              />
            </div>

            {runResult ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-4">
                <div className="flex items-center justify-between">
                  <h3 className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                    Stateless Run Output
                  </h3>
                  <span
                    className={`inline-flex rounded border px-2 py-0.5 text-xs font-medium ${VERDICT_STYLES[runResult.verdict]}`}
                  >
                    {runResult.verdict} · {runResult.executionTimeMs} ms
                  </span>
                </div>
                <div className="mt-3 grid gap-3 sm:grid-cols-2">
                  <div>
                    <p className="text-xs font-medium text-brand-slate">stdout</p>
                    <pre className="mt-1 max-h-40 overflow-auto rounded border border-brand-navy-20 bg-brand-mist p-2.5 font-mono text-xs text-brand-navy">
                      {runResult.stdout || "(empty)"}
                    </pre>
                  </div>
                  <div>
                    <p className="text-xs font-medium text-brand-slate">stderr</p>
                    <pre className="mt-1 max-h-40 overflow-auto rounded border border-brand-navy-20 bg-brand-mist p-2.5 font-mono text-xs text-brand-maroon">
                      {runResult.stderr || "(none)"}
                    </pre>
                  </div>
                </div>
              </div>
            ) : null}

            {latestSubmission ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h3 className="text-sm font-semibold text-brand-navy">
                      Graded Submission Result
                    </h3>
                    <p className="text-xs text-brand-slate">
                      {latestSubmission.passedCases}/{latestSubmission.totalCases}{" "}
                      test cases passed · Score:{" "}
                      {latestSubmission.scorePercentage}% · Runtime:{" "}
                      {latestSubmission.executionTimeMs} ms
                    </p>
                  </div>
                  <span
                    className={`inline-flex rounded border px-2.5 py-1 text-xs font-semibold ${VERDICT_STYLES[latestSubmission.verdict]}`}
                  >
                    {latestSubmission.verdict}
                  </span>
                </div>

                {latestSubmission.compilerStderr ? (
                  <pre className="mt-3 max-h-44 overflow-auto rounded border border-brand-maroon/40 bg-brand-maroon-15 p-3 font-mono text-xs text-brand-navy">
                    {latestSubmission.compilerStderr}
                  </pre>
                ) : null}

                <div className="mt-3 space-y-2">
                  {latestSubmission.caseResults.map((c) => (
                    <div
                      key={c.id}
                      className="rounded border border-brand-navy-20 bg-brand-mist p-3 text-xs"
                    >
                      <div className="flex items-center justify-between">
                        <span className="font-semibold text-brand-navy">
                          Case #{c.caseOrder + 1}{" "}
                          {c.sample ? "(Sample)" : "(Hidden)"}
                        </span>
                        <span
                          className={`inline-flex rounded border px-2 py-0.5 font-medium ${VERDICT_STYLES[c.caseVerdict]}`}
                        >
                          {c.caseVerdict} · {c.executionTimeMs} ms
                        </span>
                      </div>
                      {c.sample ? (
                        <div className="mt-2 grid gap-2 sm:grid-cols-3">
                          <div>
                            <p className="font-medium text-brand-slate">Input</p>
                            <pre className="mt-1 overflow-auto rounded bg-brand-white p-1.5 font-mono text-brand-navy">
                              {c.stdinInput ?? ""}
                            </pre>
                          </div>
                          <div>
                            <p className="font-medium text-brand-slate">Expected</p>
                            <pre className="mt-1 overflow-auto rounded bg-brand-white p-1.5 font-mono text-brand-navy">
                              {c.expectedOutput ?? ""}
                            </pre>
                          </div>
                          <div>
                            <p className="font-medium text-brand-slate">Actual</p>
                            <pre className="mt-1 overflow-auto rounded bg-brand-white p-1.5 font-mono text-brand-navy">
                              {c.actualStdout ?? ""}
                            </pre>
                          </div>
                        </div>
                      ) : (
                        <p className="mt-1 text-brand-slate">
                          Hidden test case payload is protected; only pass/fail
                          verdict and timing are displayed.
                        </p>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            ) : null}
          </section>
        </div>
      </main>

      <BrandFooter maxWidthClass="max-w-7xl" />
    </div>
  );
}
