"use client";

import Link from "next/link";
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
  ACCEPTED: "border-emerald-200 bg-emerald-50 text-emerald-800",
  WRONG_ANSWER: "border-rose-200 bg-rose-50 text-rose-800",
  TIME_LIMIT_EXCEEDED: "border-amber-200 bg-amber-50 text-amber-800",
  COMPILATION_ERROR: "border-rose-200 bg-rose-50 text-rose-800",
  RUNTIME_ERROR: "border-rose-200 bg-rose-50 text-rose-800",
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
        <p className="text-sm text-slate-600">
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
          className="rounded-md border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800"
        >
          {error || "Problem could not be loaded."}
        </div>
        <Link
          href="/compiler"
          className="inline-block rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700"
        >
          Back to Problem Catalog
        </Link>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-7xl space-y-6 px-4 py-6 sm:px-6">
      <header className="flex flex-col justify-between gap-4 border-b border-slate-200 pb-4 sm:flex-row sm:items-center">
        <div>
          <div className="flex items-center gap-2 text-xs text-slate-500">
            <Link href="/compiler" className="hover:underline">
              Coding Catalog
            </Link>
            <span>/</span>
            <span>{problem.slug}</span>
          </div>
          <h1 className="mt-1 text-xl font-semibold text-slate-900">
            {problem.title}
          </h1>
          <p className="mt-1 text-xs text-slate-600">
            Difficulty: {problem.difficulty} · Cohort: {problem.department}
            {problem.targetPassingYear ? ` (${problem.targetPassingYear})` : ""} ·
            Limits: {problem.timeLimitMs} ms / {problem.memoryLimitMb} MB
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <label htmlFor="language-select" className="text-xs font-medium text-slate-700">
            Language:
          </label>
          <select
            id="language-select"
            value={language}
            onChange={(e) =>
              selectLanguage(e.target.value as ProgrammingLanguage)
            }
            disabled={isRunning || isSubmitting}
            className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm font-medium text-slate-900"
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
            className="rounded-md border border-slate-300 bg-white px-4 py-1.5 text-sm font-medium text-slate-800 hover:bg-slate-50 disabled:opacity-50"
          >
            {isRunning ? "Running..." : "Run Sample"}
          </button>

          <button
            type="button"
            onClick={submitCode}
            disabled={isRunning || isSubmitting}
            className="rounded-md bg-slate-900 px-4 py-1.5 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
          >
            {isSubmitting ? "Grading..." : "Submit Solution"}
          </button>
        </div>
      </header>

      {actionError ? (
        <div
          role="alert"
          className="rounded-md border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
        >
          {actionError}
        </div>
      ) : null}

      <div className="grid gap-6 lg:grid-cols-12">
        <section className="space-y-5 lg:col-span-5">
          <article className="rounded-lg border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-700">
              Problem Statement
            </h2>
            <div className="mt-3 whitespace-pre-wrap text-sm leading-6 text-slate-800">
              {problem.statement}
            </div>
          </article>

          <article className="rounded-lg border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-700">
              Sample Test Cases
            </h2>
            <div className="mt-3 space-y-4">
              {problem.sampleTestCases.map((sample, idx) => (
                <div
                  key={sample.id}
                  className="rounded-md border border-slate-200 bg-slate-50 p-3 text-xs"
                >
                  <p className="font-semibold text-slate-800">
                    Sample Case #{idx + 1}
                  </p>
                  <div className="mt-2 grid gap-2 sm:grid-cols-2">
                    <div>
                      <p className="font-medium text-slate-600">Input (stdin)</p>
                      <pre className="mt-1 overflow-x-auto rounded border border-slate-200 bg-white p-2 font-mono text-slate-900">
                        {sample.stdinInput}
                      </pre>
                    </div>
                    <div>
                      <p className="font-medium text-slate-600">
                        Expected Output
                      </p>
                      <pre className="mt-1 overflow-x-auto rounded border border-slate-200 bg-white p-2 font-mono text-slate-900">
                        {sample.expectedOutput}
                      </pre>
                    </div>
                  </div>
                  {sample.explanation ? (
                    <p className="mt-2 text-slate-600">{sample.explanation}</p>
                  ) : null}
                </div>
              ))}
            </div>
          </article>

          <article className="rounded-lg border border-slate-200 bg-white p-5">
            <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-700">
              Your Recent Submissions
            </h2>
            {submissions.length === 0 ? (
              <p className="mt-2 text-xs text-slate-500">
                No graded submissions yet for this problem.
              </p>
            ) : (
              <ul className="mt-3 divide-y divide-slate-200 text-xs">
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
                      <span className="ml-2 text-slate-600">
                        {item.passedCases}/{item.totalCases} passed (
                        {item.scorePercentage}%) · {item.language}
                      </span>
                    </div>
                    <button
                      type="button"
                      onClick={() => inspectSubmission(item.id)}
                      className="font-medium text-slate-900 underline"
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

          <div className="rounded-lg border border-slate-200 bg-white p-4">
            <label
              htmlFor="custom-stdin"
              className="block text-xs font-semibold uppercase tracking-wide text-slate-700"
            >
              Custom Input (stdin for &quot;Run Sample&quot;)
            </label>
            <textarea
              id="custom-stdin"
              rows={3}
              value={customStdin}
              onChange={(e) => setCustomStdin(e.target.value)}
              className="mt-2 w-full rounded-md border border-slate-300 bg-slate-50 p-2.5 font-mono text-xs text-slate-900 focus:border-slate-500 focus:outline-none"
            />
          </div>

          {runResult ? (
            <div className="rounded-lg border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-700">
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
                  <p className="text-xs font-medium text-slate-600">stdout</p>
                  <pre className="mt-1 max-h-40 overflow-auto rounded border border-slate-200 bg-slate-50 p-2.5 font-mono text-xs text-slate-900">
                    {runResult.stdout || "(empty)"}
                  </pre>
                </div>
                <div>
                  <p className="text-xs font-medium text-slate-600">stderr</p>
                  <pre className="mt-1 max-h-40 overflow-auto rounded border border-slate-200 bg-slate-50 p-2.5 font-mono text-xs text-rose-800">
                    {runResult.stderr || "(none)"}
                  </pre>
                </div>
              </div>
            </div>
          ) : null}

          {latestSubmission ? (
            <div className="rounded-lg border border-slate-200 bg-white p-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h3 className="text-sm font-semibold text-slate-900">
                    Graded Submission Result
                  </h3>
                  <p className="text-xs text-slate-600">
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
                <pre className="mt-3 max-h-44 overflow-auto rounded border border-rose-200 bg-rose-50 p-3 font-mono text-xs text-rose-900">
                  {latestSubmission.compilerStderr}
                </pre>
              ) : null}

              <div className="mt-3 space-y-2">
                {latestSubmission.caseResults.map((c) => (
                  <div
                    key={c.id}
                    className="rounded border border-slate-200 bg-slate-50 p-3 text-xs"
                  >
                    <div className="flex items-center justify-between">
                      <span className="font-semibold text-slate-900">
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
                          <p className="font-medium text-slate-600">Input</p>
                          <pre className="mt-1 overflow-auto rounded bg-white p-1.5 font-mono">
                            {c.stdinInput ?? ""}
                          </pre>
                        </div>
                        <div>
                          <p className="font-medium text-slate-600">Expected</p>
                          <pre className="mt-1 overflow-auto rounded bg-white p-1.5 font-mono">
                            {c.expectedOutput ?? ""}
                          </pre>
                        </div>
                        <div>
                          <p className="font-medium text-slate-600">Actual</p>
                          <pre className="mt-1 overflow-auto rounded bg-white p-1.5 font-mono">
                            {c.actualStdout ?? ""}
                          </pre>
                        </div>
                      </div>
                    ) : (
                      <p className="mt-1 text-slate-500">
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
  );
}
