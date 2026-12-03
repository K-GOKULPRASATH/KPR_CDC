"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { useCompilerManage } from "../hooks/useCompilerManage";
import type {
  ProblemDifficulty,
  ProblemStatus,
  ProgrammingLanguage,
  UpsertTestCaseRequest,
} from "../types/compiler.types";

const ALL_LANGUAGES: ProgrammingLanguage[] = [
  "JAVA",
  "CPP",
  "PYTHON",
  "JAVASCRIPT",
];

interface DraftTestCaseRow {
  stdinInput: string;
  expectedOutput: string;
  isSample: boolean;
  explanation: string;
  weight: number;
}

const DEFAULT_CASES: DraftTestCaseRow[] = [
  {
    stdinInput: "2 3\n",
    expectedOutput: "5",
    isSample: true,
    explanation: "2 + 3 = 5",
    weight: 1,
  },
  {
    stdinInput: "10 25\n",
    expectedOutput: "35",
    isSample: false,
    explanation: "",
    weight: 2,
  },
];

export function CompilerManageShell() {
  const { user, isLoading: authLoading } = useAuth();
  const isStaffOrAdmin =
    user?.role === "STAFF" || user?.role === "ADMIN";
  const isDeptScopedStaff =
    user?.role === "STAFF" &&
    (user.designation === "DEPARTMENT_COORDINATOR" ||
      user.designation === "DEPARTMENT_OFFICE");

  const {
    problems,
    selectedProblem,
    submissions,
    statusFilter,
    isLoading,
    isSaving,
    error,
    successMessage,
    setStatusFilter,
    selectProblem,
    clearSelection,
    createProblem,
    updateProblem,
    publishProblem,
    archiveProblem,
  } = useCompilerManage(!authLoading && isStaffOrAdmin);

  const [title, setTitle] = useState("");
  const [slug, setSlug] = useState("");
  const [statement, setStatement] = useState("");
  const [difficulty, setDifficulty] = useState<ProblemDifficulty>("EASY");
  const [departmentInput, setDepartmentInput] = useState("");
  const [targetPassingYear, setTargetPassingYear] = useState("");
  const [allowedLanguages, setAllowedLanguages] = useState<
    ProgrammingLanguage[]
  >(["JAVA", "CPP", "PYTHON", "JAVASCRIPT"]);
  const [timeLimitMs, setTimeLimitMs] = useState(3000);
  const [memoryLimitMb, setMemoryLimitMb] = useState(256);
  const [testCases, setTestCases] =
    useState<DraftTestCaseRow[]>(DEFAULT_CASES);
  const [localError, setLocalError] = useState<string | null>(null);

  const effectiveDepartment = isDeptScopedStaff
    ? user?.department ?? ""
    : departmentInput || user?.department || "ALL";

  const populateFormFromSelection = async (problemId: string) => {
    setLocalError(null);
    await selectProblem(problemId);
  };

  const resetFormForNew = () => {
    clearSelection();
    setTitle("");
    setSlug("");
    setStatement("");
    setDifficulty("EASY");
    setDepartmentInput(isDeptScopedStaff ? user?.department ?? "" : "ALL");
    setTargetPassingYear("");
    setAllowedLanguages(["JAVA", "CPP", "PYTHON", "JAVASCRIPT"]);
    setTimeLimitMs(3000);
    setMemoryLimitMb(256);
    setTestCases(DEFAULT_CASES);
    setLocalError(null);
  };

  const loadSelectedIntoForm = () => {
    if (!selectedProblem) return;
    setTitle(selectedProblem.title);
    setSlug(selectedProblem.slug);
    setStatement(selectedProblem.statement);
    setDifficulty(selectedProblem.difficulty);
    setDepartmentInput(selectedProblem.department);
    setTargetPassingYear(
      selectedProblem.targetPassingYear !== null
        ? String(selectedProblem.targetPassingYear)
        : ""
    );
    setAllowedLanguages(selectedProblem.allowedLanguages);
    setTimeLimitMs(selectedProblem.timeLimitMs);
    setMemoryLimitMb(selectedProblem.memoryLimitMb);
    setTestCases(
      selectedProblem.testCases.map((tc) => ({
        stdinInput: tc.stdinInput,
        expectedOutput: tc.expectedOutput,
        isSample: tc.isSample,
        explanation: tc.explanation ?? "",
        weight: tc.weight,
      }))
    );
    setLocalError(null);
  };

  const toggleLanguage = (lang: ProgrammingLanguage) => {
    setAllowedLanguages((prev) =>
      prev.includes(lang) ? prev.filter((item) => item !== lang) : [...prev, lang]
    );
  };

  const updateCaseRow = (
    index: number,
    patch: Partial<DraftTestCaseRow>
  ) => {
    setTestCases((prev) =>
      prev.map((row, idx) => (idx === index ? { ...row, ...patch } : row))
    );
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setLocalError(null);

    if (allowedLanguages.length === 0) {
      setLocalError("Select at least one allowed programming language.");
      return;
    }
    if (testCases.length === 0) {
      setLocalError("Add at least one test case.");
      return;
    }

    const formattedCases: UpsertTestCaseRequest[] = testCases.map(
      (tc, index) => ({
        displayOrder: index,
        stdinInput: tc.stdinInput,
        expectedOutput: tc.expectedOutput,
        isSample: tc.isSample,
        explanation: tc.explanation.trim() || null,
        weight: Math.max(1, Number(tc.weight) || 1),
      })
    );

    const parsedYear = targetPassingYear.trim()
      ? Number(targetPassingYear.trim())
      : null;

    const payload = {
      title: title.trim(),
      slug: slug.trim() || null,
      statement: statement.trim(),
      difficulty,
      department: effectiveDepartment.trim(),
      targetPassingYear: parsedYear,
      allowedLanguages,
      timeLimitMs,
      memoryLimitMb,
      testCases: formattedCases,
    };

    if (selectedProblem) {
      await updateProblem(selectedProblem.id, payload);
    } else {
      await createProblem(payload);
    }
  };

  if (authLoading) {
    return (
      <main className="mx-auto max-w-6xl px-4 py-8 sm:px-6">
        <p className="text-sm text-slate-600">Loading management console...</p>
      </main>
    );
  }

  if (!isStaffOrAdmin) {
    return (
      <main className="mx-auto max-w-4xl space-y-4 px-4 py-8 sm:px-6">
        <div
          role="alert"
          className="rounded-md border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800"
        >
          Access restricted. Staff or Admin credentials are required to author
          coding problems.
        </div>
        <Link
          href="/compiler"
          className="inline-block rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700"
        >
          Go to Coding Practice Catalog
        </Link>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-7xl space-y-6 px-4 py-8 sm:px-6">
      <header className="flex flex-col justify-between gap-4 border-b border-slate-200 pb-5 sm:flex-row sm:items-center">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
            Compiler &amp; Sandbox Governance
          </p>
          <h1 className="mt-1 text-2xl font-semibold text-slate-900">
            Coding Problem Authoring Console
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Signed in as {user?.email} ({user?.designation.replaceAll("_", " ")}
            {user?.department ? ` · ${user.department}` : ""}).
          </p>
        </div>

        <div className="flex items-center gap-3">
          <Link
            href="/dashboard"
            className="rounded-md border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            Dashboard
          </Link>
          <button
            type="button"
            onClick={resetFormForNew}
            className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            New Draft Problem
          </button>
        </div>
      </header>

      {error || localError ? (
        <div
          role="alert"
          className="rounded-md border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
        >
          {localError || error}
        </div>
      ) : null}

      {successMessage ? (
        <div
          role="status"
          className="rounded-md border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800"
        >
          {successMessage}
        </div>
      ) : null}

      <div className="grid gap-6 lg:grid-cols-12">
        <section className="space-y-4 lg:col-span-5">
          <div className="flex items-center justify-between rounded-lg border border-slate-200 bg-white p-3">
            <h2 className="text-sm font-semibold text-slate-900">
              Authored Problems ({problems.length})
            </h2>
            <select
              aria-label="Filter problems by status"
              value={statusFilter}
              onChange={(e) =>
                setStatusFilter(e.target.value as ProblemStatus | "")
              }
              className="rounded border border-slate-300 bg-white px-2.5 py-1 text-xs text-slate-800"
            >
              <option value="">All Statuses</option>
              <option value="DRAFT">Draft</option>
              <option value="PUBLISHED">Published</option>
              <option value="ARCHIVED">Archived</option>
            </select>
          </div>

          {isLoading ? (
            <div className="rounded-lg border border-slate-200 bg-white p-6 text-center text-sm text-slate-500">
              Loading problems...
            </div>
          ) : problems.length === 0 ? (
            <div className="rounded-lg border border-slate-200 bg-white p-6 text-center text-sm text-slate-500">
              No problems created for this filter yet.
            </div>
          ) : (
            <ul className="space-y-2">
              {problems.map((p) => (
                <li
                  key={p.id}
                  className={`rounded-lg border bg-white p-4 ${
                    selectedProblem?.id === p.id
                      ? "border-slate-900 ring-1 ring-slate-900"
                      : "border-slate-200"
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="font-medium text-slate-900">{p.title}</p>
                      <p className="mt-0.5 text-xs text-slate-500">
                        {p.difficulty} · {p.department}
                        {p.targetPassingYear ? ` (${p.targetPassingYear})` : ""}{" "}
                        · {p.sampleCaseCount} sample / {p.hiddenCaseCount} hidden
                      </p>
                    </div>
                    <span className="rounded border border-slate-300 bg-slate-50 px-2 py-0.5 text-xs font-medium text-slate-700">
                      {p.status}
                    </span>
                  </div>

                  <div className="mt-3 flex flex-wrap items-center gap-2 text-xs">
                    <button
                      type="button"
                      onClick={() => populateFormFromSelection(p.id)}
                      className="rounded border border-slate-300 bg-white px-2.5 py-1 font-medium text-slate-700 hover:bg-slate-50"
                    >
                      Inspect
                    </button>
                    {p.status === "DRAFT" ? (
                      <button
                        type="button"
                        disabled={isSaving}
                        onClick={() => publishProblem(p.id)}
                        className="rounded bg-slate-900 px-2.5 py-1 font-medium text-white hover:bg-slate-800 disabled:opacity-50"
                      >
                        Publish
                      </button>
                    ) : null}
                    {p.status !== "ARCHIVED" ? (
                      <button
                        type="button"
                        disabled={isSaving}
                        onClick={() => archiveProblem(p.id)}
                        className="rounded border border-rose-300 bg-white px-2.5 py-1 font-medium text-rose-700 hover:bg-rose-50 disabled:opacity-50"
                      >
                        Archive
                      </button>
                    ) : null}
                    <span className="ml-auto text-slate-500">
                      {p.acceptedCount}/{p.submissionCount} accepted
                    </span>
                  </div>
                </li>
              ))}
            </ul>
          )}

          {selectedProblem ? (
            <div className="rounded-lg border border-slate-200 bg-white p-4">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-700">
                  Selected Problem Submissions ({submissions.length})
                </h3>
                <button
                  type="button"
                  onClick={loadSelectedIntoForm}
                  className="text-xs font-medium text-slate-900 underline"
                >
                  Load into Editor Form
                </button>
              </div>
              {submissions.length === 0 ? (
                <p className="mt-2 text-xs text-slate-500">
                  No student submissions recorded yet.
                </p>
              ) : (
                <ul className="mt-3 divide-y divide-slate-200 text-xs">
                  {submissions.map((sub) => (
                    <li
                      key={sub.id}
                      className="flex items-center justify-between py-2"
                    >
                      <div>
                        <p className="font-medium text-slate-900">
                          {sub.studentEmail}
                        </p>
                        <p className="text-slate-500">
                          {sub.studentDepartment}
                          {sub.studentPassingYear
                            ? ` (${sub.studentPassingYear})`
                            : ""}{" "}
                          · {sub.language}
                        </p>
                      </div>
                      <div className="text-right">
                        <p className="font-semibold text-slate-900">
                          {sub.verdict}
                        </p>
                        <p className="text-slate-500">
                          {sub.passedCases}/{sub.totalCases} ({sub.scorePercentage}
                          %)
                        </p>
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          ) : null}
        </section>

        <section className="rounded-lg border border-slate-200 bg-white p-5 lg:col-span-7">
          <h2 className="text-base font-semibold text-slate-900">
            {selectedProblem
              ? `Editing: ${selectedProblem.title}`
              : "Create Coding Problem Draft"}
          </h2>
          <p className="mt-1 text-xs text-slate-500">
            Publishing requires at least 1 sample case and at least 1 hidden
            test case.
          </p>

          <form onSubmit={handleSubmit} className="mt-4 space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label
                  htmlFor="prob-title"
                  className="block text-xs font-medium text-slate-700"
                >
                  Title
                </label>
                <input
                  id="prob-title"
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900"
                />
              </div>

              <div>
                <label
                  htmlFor="prob-slug"
                  className="block text-xs font-medium text-slate-700"
                >
                  Slug (optional)
                </label>
                <input
                  id="prob-slug"
                  value={slug}
                  onChange={(e) => setSlug(e.target.value)}
                  placeholder="auto-generated-from-title"
                  className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900"
                />
              </div>
            </div>

            <div>
              <label
                htmlFor="prob-statement"
                className="block text-xs font-medium text-slate-700"
              >
                Problem Statement
              </label>
              <textarea
                id="prob-statement"
                required
                rows={5}
                value={statement}
                onChange={(e) => setStatement(e.target.value)}
                className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900"
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-3">
              <div>
                <label
                  htmlFor="prob-difficulty"
                  className="block text-xs font-medium text-slate-700"
                >
                  Difficulty
                </label>
                <select
                  id="prob-difficulty"
                  value={difficulty}
                  onChange={(e) =>
                    setDifficulty(e.target.value as ProblemDifficulty)
                  }
                  className="mt-1 w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900"
                >
                  <option value="EASY">EASY</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="HARD">HARD</option>
                </select>
              </div>

              <div>
                <label
                  htmlFor="prob-dept"
                  className="block text-xs font-medium text-slate-700"
                >
                  Target Department
                </label>
                <input
                  id="prob-dept"
                  required
                  disabled={isDeptScopedStaff}
                  value={effectiveDepartment}
                  onChange={(e) => setDepartmentInput(e.target.value)}
                  placeholder="ALL or CSE"
                  className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900 disabled:bg-slate-100"
                />
              </div>

              <div>
                <label
                  htmlFor="prob-year"
                  className="block text-xs font-medium text-slate-700"
                >
                  Passing Year (optional)
                </label>
                <input
                  id="prob-year"
                  type="number"
                  min={2000}
                  max={2100}
                  value={targetPassingYear}
                  onChange={(e) => setTargetPassingYear(e.target.value)}
                  placeholder="All cohorts"
                  className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900"
                />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <span className="block text-xs font-medium text-slate-700">
                  Allowed Languages
                </span>
                <div className="mt-2 flex flex-wrap gap-3">
                  {ALL_LANGUAGES.map((lang) => (
                    <label
                      key={lang}
                      className="flex items-center gap-1.5 text-xs text-slate-800"
                    >
                      <input
                        type="checkbox"
                        checked={allowedLanguages.includes(lang)}
                        onChange={() => toggleLanguage(lang)}
                      />
                      {lang}
                    </label>
                  ))}
                </div>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label
                    htmlFor="prob-time"
                    className="block text-xs font-medium text-slate-700"
                  >
                    Time Limit (ms)
                  </label>
                  <input
                    id="prob-time"
                    type="number"
                    min={500}
                    max={5000}
                    value={timeLimitMs}
                    onChange={(e) => setTimeLimitMs(Number(e.target.value))}
                    className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900"
                  />
                </div>
                <div>
                  <label
                    htmlFor="prob-memory"
                    className="block text-xs font-medium text-slate-700"
                  >
                    Memory Limit (MB)
                  </label>
                  <input
                    id="prob-memory"
                    type="number"
                    min={64}
                    max={512}
                    value={memoryLimitMb}
                    onChange={(e) => setMemoryLimitMb(Number(e.target.value))}
                    className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm text-slate-900"
                  />
                </div>
              </div>
            </div>

            <div className="space-y-3 border-t border-slate-200 pt-4">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-700">
                  Test Cases ({testCases.length})
                </h3>
                <button
                  type="button"
                  onClick={() =>
                    setTestCases((prev) => [
                      ...prev,
                      {
                        stdinInput: "",
                        expectedOutput: "",
                        isSample: false,
                        explanation: "",
                        weight: 1,
                      },
                    ])
                  }
                  className="rounded border border-slate-300 bg-white px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  Add Test Case
                </button>
              </div>

              {testCases.map((tc, index) => (
                <div
                  key={index}
                  className="space-y-2 rounded-md border border-slate-200 bg-slate-50 p-3 text-xs"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-semibold text-slate-800">
                      Case #{index + 1}
                    </span>
                    <div className="flex items-center gap-3">
                      <label className="flex items-center gap-1.5 text-slate-700">
                        <input
                          type="checkbox"
                          checked={tc.isSample}
                          onChange={(e) =>
                            updateCaseRow(index, {
                              isSample: e.target.checked,
                            })
                          }
                        />
                        Sample (visible to students)
                      </label>
                      <button
                        type="button"
                        disabled={testCases.length <= 1}
                        onClick={() =>
                          setTestCases((prev) =>
                            prev.filter((_, i) => i !== index)
                          )
                        }
                        className="text-rose-700 underline disabled:opacity-40"
                      >
                        Remove
                      </button>
                    </div>
                  </div>

                  <div className="grid gap-2 sm:grid-cols-2">
                    <div>
                      <label className="block font-medium text-slate-600">
                        stdinInput
                      </label>
                      <textarea
                        rows={2}
                        value={tc.stdinInput}
                        onChange={(e) =>
                          updateCaseRow(index, { stdinInput: e.target.value })
                        }
                        className="mt-1 w-full rounded border border-slate-300 bg-white p-2 font-mono text-slate-900"
                      />
                    </div>
                    <div>
                      <label className="block font-medium text-slate-600">
                        expectedOutput
                      </label>
                      <textarea
                        rows={2}
                        value={tc.expectedOutput}
                        onChange={(e) =>
                          updateCaseRow(index, {
                            expectedOutput: e.target.value,
                          })
                        }
                        className="mt-1 w-full rounded border border-slate-300 bg-white p-2 font-mono text-slate-900"
                      />
                    </div>
                  </div>
                </div>
              ))}
            </div>

            <div className="flex justify-end gap-3 pt-2">
              <button
                type="submit"
                disabled={isSaving}
                className="rounded-md bg-slate-900 px-5 py-2 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-50"
              >
                {isSaving
                  ? "Saving..."
                  : selectedProblem
                  ? "Save Problem Updates"
                  : "Create Problem Draft"}
              </button>
            </div>
          </form>
        </section>
      </div>
    </main>
  );
}
