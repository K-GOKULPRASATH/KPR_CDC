"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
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
        <p className="text-sm text-brand-slate">Loading management console...</p>
      </main>
    );
  }

  if (!isStaffOrAdmin) {
    return (
      <main className="mx-auto max-w-4xl space-y-4 px-4 py-8 sm:px-6">
        <div
          role="alert"
          className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 p-4 text-sm font-medium text-brand-navy"
        >
          Access restricted. Staff or Admin credentials are required to author
          coding problems.
        </div>
        <Link
          href="/compiler"
          className="inline-block rounded-md border border-brand-navy-20 bg-brand-white px-4 py-2 text-sm font-medium text-brand-navy"
        >
          Go to Coding Practice Catalog
        </Link>
      </main>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Coding Authoring Console" maxWidthClass="max-w-7xl">
        <div className="flex items-center gap-3">
          <Link
            href="/dashboard"
            className="rounded-md border border-brand-foil-silver/60 px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80"
          >
            Dashboard
          </Link>
          <button
            type="button"
            onClick={resetFormForNew}
            className="rounded-md bg-brand-deep-teal px-3.5 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80"
          >
            New Draft Problem
          </button>
        </div>
      </BrandHeader>

      <main className="mx-auto w-full max-w-7xl flex-1 space-y-6 px-4 py-8 sm:px-6">
        <div className="border-b border-brand-navy-20 pb-5">
          <p className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-deep-teal">
            Compiler &amp; Sandbox Governance
          </p>
          <h1 className="mt-1 font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
            Coding Problem Authoring Console
          </h1>
          <p className="mt-1 text-sm text-brand-slate">
            Signed in as {user?.email} ({user?.designation.replaceAll("_", " ")}
            {user?.department ? ` · ${user.department}` : ""}).
          </p>
        </div>

        {error || localError ? (
          <div
            role="alert"
            className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-4 py-3 text-sm font-medium text-brand-navy"
          >
            {localError || error}
          </div>
        ) : null}

        {successMessage ? (
          <div
            role="status"
            className="rounded-md border border-brand-mint bg-brand-mint-30 px-4 py-3 text-sm font-medium text-brand-navy"
          >
            {successMessage}
          </div>
        ) : null}

        <div className="grid gap-6 lg:grid-cols-12">
          <section className="space-y-4 lg:col-span-5">
            <div className="flex items-center justify-between rounded-lg border border-brand-navy-20 bg-brand-white p-3">
              <h2 className="text-sm font-semibold text-brand-navy">
                Authored Problems ({problems.length})
              </h2>
              <select
                aria-label="Filter problems by status"
                value={statusFilter}
                onChange={(e) =>
                  setStatusFilter(e.target.value as ProblemStatus | "")
                }
                className="rounded border border-brand-navy-20 bg-brand-white px-2.5 py-1 text-xs text-brand-navy focus:border-brand-deep-teal focus:outline-none"
              >
                <option value="">All Statuses</option>
                <option value="DRAFT">Draft</option>
                <option value="PUBLISHED">Published</option>
                <option value="ARCHIVED">Archived</option>
              </select>
            </div>

            {isLoading ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-center text-sm text-brand-slate">
                Loading problems...
              </div>
            ) : problems.length === 0 ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-center text-sm text-brand-slate">
                No problems created for this filter yet.
              </div>
            ) : (
              <ul className="space-y-2">
                {problems.map((p) => (
                  <li
                    key={p.id}
                    className={`rounded-lg border bg-brand-white p-4 ${
                      selectedProblem?.id === p.id
                        ? "border-brand-navy ring-1 ring-brand-navy"
                        : "border-brand-navy-20"
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-medium text-brand-navy">{p.title}</p>
                        <p className="mt-0.5 text-xs text-brand-slate">
                          {p.difficulty} · {p.department}
                          {p.targetPassingYear ? ` (${p.targetPassingYear})` : ""}{" "}
                          · {p.sampleCaseCount} sample / {p.hiddenCaseCount} hidden
                        </p>
                      </div>
                      <span className="rounded border border-brand-navy-20 bg-brand-mist px-2 py-0.5 text-xs font-medium text-brand-navy">
                        {p.status}
                      </span>
                    </div>

                    <div className="mt-3 flex flex-wrap items-center gap-2 text-xs">
                      <button
                        type="button"
                        onClick={() => populateFormFromSelection(p.id)}
                        className="rounded border border-brand-navy-20 bg-brand-white px-2.5 py-1 font-medium text-brand-navy hover:bg-brand-mist"
                      >
                        Inspect
                      </button>
                      {p.status === "DRAFT" ? (
                        <button
                          type="button"
                          disabled={isSaving}
                          onClick={() => publishProblem(p.id)}
                          className="rounded bg-brand-deep-teal px-2.5 py-1 font-medium text-brand-white hover:bg-brand-navy disabled:opacity-50"
                        >
                          Publish
                        </button>
                      ) : null}
                      {p.status !== "ARCHIVED" ? (
                        <button
                          type="button"
                          disabled={isSaving}
                          onClick={() => archiveProblem(p.id)}
                          className="rounded border border-brand-maroon bg-brand-white px-2.5 py-1 font-medium text-brand-maroon hover:bg-brand-maroon-15 disabled:opacity-50"
                        >
                          Archive
                        </button>
                      ) : null}
                      <span className="ml-auto text-brand-slate">
                        {p.acceptedCount}/{p.submissionCount} accepted
                      </span>
                    </div>
                  </li>
                ))}
              </ul>
            )}

            {selectedProblem ? (
              <div className="rounded-lg border border-brand-navy-20 bg-brand-white p-4">
                <div className="flex items-center justify-between">
                  <h3 className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                    Selected Problem Submissions ({submissions.length})
                  </h3>
                  <button
                    type="button"
                    onClick={loadSelectedIntoForm}
                    className="text-xs font-medium text-brand-deep-teal underline"
                  >
                    Load into Editor Form
                  </button>
                </div>
                {submissions.length === 0 ? (
                  <p className="mt-2 text-xs text-brand-slate">
                    No student submissions recorded yet.
                  </p>
                ) : (
                  <ul className="mt-3 divide-y divide-brand-navy-10 text-xs">
                    {submissions.map((sub) => (
                      <li
                        key={sub.id}
                        className="flex items-center justify-between py-2"
                      >
                        <div>
                          <p className="font-medium text-brand-navy">
                            {sub.studentEmail}
                          </p>
                          <p className="text-brand-slate">
                            {sub.studentDepartment}
                            {sub.studentPassingYear
                              ? ` (${sub.studentPassingYear})`
                              : ""}{" "}
                            · {sub.language}
                          </p>
                        </div>
                        <div className="text-right">
                          <p className="font-semibold text-brand-navy">
                            {sub.verdict}
                          </p>
                          <p className="text-brand-slate">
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

          <section className="rounded-lg border border-brand-navy-20 bg-brand-white p-5 lg:col-span-7">
            <h2 className="font-display text-lg font-bold text-brand-navy">
              {selectedProblem
                ? `Editing: ${selectedProblem.title}`
                : "Create Coding Problem Draft"}
            </h2>
            <p className="mt-1 text-xs text-brand-slate">
              Publishing requires at least 1 sample case and at least 1 hidden
              test case.
            </p>

            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label
                    htmlFor="prob-title"
                    className="block text-xs font-medium text-brand-navy"
                  >
                    Title
                  </label>
                  <input
                    id="prob-title"
                    required
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                  />
                </div>

                <div>
                  <label
                    htmlFor="prob-slug"
                    className="block text-xs font-medium text-brand-navy"
                  >
                    Slug (optional)
                  </label>
                  <input
                    id="prob-slug"
                    value={slug}
                    onChange={(e) => setSlug(e.target.value)}
                    placeholder="auto-generated-from-title"
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                  />
                </div>
              </div>

              <div>
                <label
                  htmlFor="prob-statement"
                  className="block text-xs font-medium text-brand-navy"
                >
                  Problem Statement
                </label>
                <textarea
                  id="prob-statement"
                  required
                  rows={5}
                  value={statement}
                  onChange={(e) => setStatement(e.target.value)}
                  className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                />
              </div>

              <div className="grid gap-4 sm:grid-cols-3">
                <div>
                  <label
                    htmlFor="prob-difficulty"
                    className="block text-xs font-medium text-brand-navy"
                  >
                    Difficulty
                  </label>
                  <select
                    id="prob-difficulty"
                    value={difficulty}
                    onChange={(e) =>
                      setDifficulty(e.target.value as ProblemDifficulty)
                    }
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                  >
                    <option value="EASY">EASY</option>
                    <option value="MEDIUM">MEDIUM</option>
                    <option value="HARD">HARD</option>
                  </select>
                </div>

                <div>
                  <label
                    htmlFor="prob-dept"
                    className="block text-xs font-medium text-brand-navy"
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
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy disabled:bg-brand-mist"
                  />
                </div>

                <div>
                  <label
                    htmlFor="prob-year"
                    className="block text-xs font-medium text-brand-navy"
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
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                  />
                </div>
              </div>

              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <span className="block text-xs font-medium text-brand-navy">
                    Allowed Languages
                  </span>
                  <div className="mt-2 flex flex-wrap gap-3">
                    {ALL_LANGUAGES.map((lang) => (
                      <label
                        key={lang}
                        className="flex items-center gap-1.5 text-xs text-brand-navy"
                      >
                        <input
                          type="checkbox"
                          checked={allowedLanguages.includes(lang)}
                          onChange={() => toggleLanguage(lang)}
                          className="accent-brand-deep-teal"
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
                      className="block text-xs font-medium text-brand-navy"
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
                      className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                    />
                  </div>
                  <div>
                    <label
                      htmlFor="prob-memory"
                      className="block text-xs font-medium text-brand-navy"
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
                      className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                    />
                  </div>
                </div>
              </div>

              <div className="space-y-3 border-t border-brand-navy-20 pt-4">
                <div className="flex items-center justify-between">
                  <h3 className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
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
                    className="rounded border border-brand-navy-20 bg-brand-white px-2.5 py-1 text-xs font-medium text-brand-navy hover:bg-brand-mist"
                  >
                    Add Test Case
                  </button>
                </div>

                {testCases.map((tc, index) => (
                  <div
                    key={index}
                    className="space-y-2 rounded-md border border-brand-navy-20 bg-brand-mist p-3 text-xs"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-semibold text-brand-navy">
                        Case #{index + 1}
                      </span>
                      <div className="flex items-center gap-3">
                        <label className="flex items-center gap-1.5 text-brand-navy">
                          <input
                            type="checkbox"
                            checked={tc.isSample}
                            onChange={(e) =>
                              updateCaseRow(index, {
                                isSample: e.target.checked,
                              })
                            }
                            className="accent-brand-deep-teal"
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
                          className="font-medium text-brand-maroon underline disabled:opacity-40"
                        >
                          Remove
                        </button>
                      </div>
                    </div>

                    <div className="grid gap-2 sm:grid-cols-2">
                      <div>
                        <label className="block font-medium text-brand-slate">
                          stdinInput
                        </label>
                        <textarea
                          rows={2}
                          value={tc.stdinInput}
                          onChange={(e) =>
                            updateCaseRow(index, { stdinInput: e.target.value })
                          }
                          className="mt-1 w-full rounded border border-brand-navy-20 bg-brand-white p-2 font-mono text-brand-navy focus:border-brand-deep-teal focus:outline-none"
                        />
                      </div>
                      <div>
                        <label className="block font-medium text-brand-slate">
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
                          className="mt-1 w-full rounded border border-brand-navy-20 bg-brand-white p-2 font-mono text-brand-navy focus:border-brand-deep-teal focus:outline-none"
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
                  className="rounded-md bg-brand-navy px-5 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 disabled:opacity-50"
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

      <BrandFooter maxWidthClass="max-w-7xl" />
    </div>
  );
}
