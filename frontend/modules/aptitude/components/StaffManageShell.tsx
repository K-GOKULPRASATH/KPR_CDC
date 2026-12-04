"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import { ApiError } from "@/modules/auth/types/auth.types";
import { describeUserScope } from "@/modules/auth/utils/kprietEmailPolicy";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
import { aptitudeService } from "@/modules/aptitude/services/aptitudeService";
import type {
  AdminAttemptSummaryResponse,
  AdminProctoringReportResponse,
  AdminQuestionResponse,
  AdminTestSummaryResponse,
  AssignmentMode,
  Difficulty,
  QuestionCategory,
} from "@/modules/aptitude/types/aptitude.types";

export function StaffManageShell() {
  const { user } = useAuth();
  const [questions, setQuestions] = useState<AdminQuestionResponse[]>([]);
  const [tests, setTests] = useState<AdminTestSummaryResponse[]>([]);
  const [selectedTestId, setSelectedTestId] = useState<string | null>(null);
  const [attempts, setAttempts] = useState<AdminAttemptSummaryResponse[]>([]);
  const [report, setReport] = useState<AdminProctoringReportResponse | null>(
    null
  );
  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);

  // Create question state
  const [qTitle, setQTitle] = useState("");
  const [qPrompt, setQPrompt] = useState("");
  const [qCategory, setQCategory] =
    useState<QuestionCategory>("QUANTITATIVE");
  const [qDifficulty, setQDifficulty] = useState<Difficulty>("MEDIUM");
  const [qOptionsText, setQOptionsText] = useState(
    "Option A\nOption B\nOption C\nOption D"
  );
  const [qCorrectIndex, setQCorrectIndex] = useState(0);
  const [qMarks, setQMarks] = useState(1);

  // Create test state
  const [tTitle, setTTitle] = useState("");
  const [tDepartment, setTDepartment] = useState(user?.department ?? "CSBS");
  const [tPassingYear, setTPassingYear] = useState("2027");
  const [tAssignmentMode, setTAssignmentMode] =
    useState<AssignmentMode>("DEPARTMENT");
  const [tDurationMinutes, setTDurationMinutes] = useState(30);
  const [tMaxStrikes, setTMaxStrikes] = useState(3);
  const [tProctoringRequired, setTProctoringRequired] = useState(true);
  const [selectedQuestionIds, setSelectedQuestionIds] = useState<string[]>([]);
  const [assignEmailsRaw, setAssignEmailsRaw] = useState("");

  const refreshData = useCallback(async () => {
    try {
      const [qPage, tPage] = await Promise.all([
        aptitudeService.listQuestions({ active: true, size: 50 }),
        aptitudeService.listAdminTests({ size: 50 }),
      ]);
      setQuestions(qPage.content);
      setTests(tPage.content);
      setErrorMessage(null);
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to load aptitude management data."
      );
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    Promise.all([
      aptitudeService.listQuestions({ active: true, size: 50 }),
      aptitudeService.listAdminTests({ size: 50 }),
    ])
      .then(([qPage, tPage]) => {
        if (!cancelled) {
          setQuestions(qPage.content);
          setTests(tPage.content);
          if (user?.department) {
            setTDepartment(user.department);
          }
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setErrorMessage(
            error instanceof ApiError
              ? error.detail
              : "Unable to load aptitude management data."
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [user?.department]);

  async function handleCreateQuestion(e: FormEvent) {
    e.preventDefault();
    setErrorMessage(null);
    setNoticeMessage(null);

    const lines = qOptionsText
      .split("\n")
      .map((line) => line.trim())
      .filter(Boolean);
    if (lines.length < 2 || lines.length > 6) {
      setErrorMessage("Provide between 2 and 6 non-empty option lines.");
      return;
    }

    try {
      await aptitudeService.createQuestion({
        title: qTitle.trim(),
        prompt: qPrompt.trim(),
        category: qCategory,
        difficulty: qDifficulty,
        options: lines.map((text, index) => ({ index, text })),
        correctOptionIndex: qCorrectIndex,
        marks: qMarks,
        negativeMarks: 0,
      });
      setQTitle("");
      setQPrompt("");
      setNoticeMessage("Question added to bank.");
      await refreshData();
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to create question."
      );
    }
  }

  async function handleCreateTest(e: FormEvent) {
    e.preventDefault();
    setErrorMessage(null);
    setNoticeMessage(null);

    if (selectedQuestionIds.length === 0) {
      setErrorMessage("Select at least one question for the assessment.");
      return;
    }

    const parsedYear = tPassingYear.trim()
      ? Number.parseInt(tPassingYear.trim(), 10)
      : null;

    try {
      await aptitudeService.createTest({
        title: tTitle.trim(),
        department: tDepartment.trim(),
        targetPassingYear: Number.isNaN(parsedYear) ? null : parsedYear,
        assignmentMode: tAssignmentMode,
        durationMinutes: tDurationMinutes,
        maxStrikes: tMaxStrikes,
        passPercentage: 50,
        shuffleQuestions: false,
        proctoringRequired: tProctoringRequired,
        questions: selectedQuestionIds.map((questionId, displayOrder) => ({
          questionId,
          displayOrder,
        })),
      });
      setTTitle("");
      setSelectedQuestionIds([]);
      setNoticeMessage("Assessment created in DRAFT status.");
      await refreshData();
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError ? error.detail : "Unable to create test."
      );
    }
  }

  async function handlePublishTest(testId: string) {
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      await aptitudeService.publishTest(testId);
      setNoticeMessage("Assessment published.");
      await refreshData();
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError ? error.detail : "Unable to publish test."
      );
    }
  }

  async function handleAssignCandidates(testId: string) {
    const emails = assignEmailsRaw
      .split(/[\s,]+/)
      .map((s) => s.trim())
      .filter(Boolean);
    if (emails.length === 0) {
      setErrorMessage("Enter one or more student @kpriet.ac.in emails.");
      return;
    }
    setErrorMessage(null);
    setNoticeMessage(null);
    try {
      const res = await aptitudeService.assignCandidates(testId, emails);
      setNoticeMessage(
        `Assigned ${res.addedCount} new candidate(s) (total: ${res.totalAssigned}).`
      );
      setAssignEmailsRaw("");
      await refreshData();
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to assign candidates."
      );
    }
  }

  async function handleLoadAttempts(testId: string) {
    setSelectedTestId(testId);
    setReport(null);
    try {
      const res = await aptitudeService.listTestAttempts(testId, { size: 50 });
      setAttempts(res.content);
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to load test attempts."
      );
    }
  }

  async function handleLoadReport(attemptId: string) {
    try {
      const data = await aptitudeService.getAttemptReport(attemptId);
      setReport(data);
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to load proctoring report."
      );
    }
  }

  function toggleQuestionSelection(id: string) {
    setSelectedQuestionIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  }

  if (isLoading) {
    return (
      <div className="min-h-screen bg-brand-mist px-6 py-12">
        <div className="mx-auto flex max-w-6xl items-center gap-3 rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs">
          <SpinnerIcon />
          <span>Loading Assessment Management Workspace...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Assessment Management">
        <div className="flex items-center gap-3">
          {user && (
            <span className="hidden text-xs font-medium text-brand-foil-silver md:inline">
              {describeUserScope(
                user.designation,
                user.department,
                user.passingYear
              )}
            </span>
          )}
          <Link
            href="/dashboard"
            className="rounded-md border border-brand-foil-silver/60 px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
          >
            Dashboard
          </Link>
        </div>
      </BrandHeader>

      <main className="mx-auto w-full max-w-6xl flex-1 space-y-8 px-6 py-8">
        <div>
          <h1 className="font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
            Aptitude Assessment Management
          </h1>
        </div>

        {errorMessage && (
          <div
            role="alert"
            className="rounded-lg border border-brand-maroon/40 bg-brand-maroon-15 px-4 py-3 text-sm font-medium text-brand-navy"
          >
            {errorMessage}
          </div>
        )}
        {noticeMessage && (
          <div
            role="status"
            className="rounded-lg border border-brand-mint bg-brand-mint-30 px-4 py-3 text-sm font-medium text-brand-navy"
          >
            {noticeMessage}
          </div>
        )}

        <div className="grid gap-6 lg:grid-cols-2">
          <section className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 shadow-xs">
            <h2 className="font-display text-lg font-bold text-brand-navy">
              Add Question to Bank
            </h2>
            <form onSubmit={handleCreateQuestion} className="mt-4 space-y-3">
              <input
                type="text"
                required
                placeholder="Question title"
                value={qTitle}
                onChange={(e) => setQTitle(e.target.value)}
                className="w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
              />
              <textarea
                required
                rows={3}
                placeholder="Question prompt..."
                value={qPrompt}
                onChange={(e) => setQPrompt(e.target.value)}
                className="w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
              />
              <div className="grid grid-cols-2 gap-3">
                <select
                  value={qCategory}
                  onChange={(e) =>
                    setQCategory(e.target.value as QuestionCategory)
                  }
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                >
                  <option value="QUANTITATIVE">Quantitative</option>
                  <option value="LOGICAL">Logical</option>
                  <option value="VERBAL">Verbal</option>
                  <option value="TECHNICAL_MCQ">Technical MCQ</option>
                </select>
                <select
                  value={qDifficulty}
                  onChange={(e) => setQDifficulty(e.target.value as Difficulty)}
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                >
                  <option value="EASY">Easy</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HARD">Hard</option>
                </select>
              </div>
              <textarea
                rows={4}
                value={qOptionsText}
                onChange={(e) => setQOptionsText(e.target.value)}
                placeholder="One option per line (2..6 lines)"
                className="w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 font-mono text-xs text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
              />
              <div className="grid grid-cols-2 gap-3">
                <label className="text-xs text-brand-slate">
                  Correct option index (0-based)
                  <input
                    type="number"
                    min={0}
                    max={5}
                    value={qCorrectIndex}
                    onChange={(e) =>
                      setQCorrectIndex(Number.parseInt(e.target.value, 10) || 0)
                    }
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                  />
                </label>
                <label className="text-xs text-brand-slate">
                  Marks
                  <input
                    type="number"
                    min={1}
                    value={qMarks}
                    onChange={(e) =>
                      setQMarks(Number.parseInt(e.target.value, 10) || 1)
                    }
                    className="mt-1 w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                  />
                </label>
              </div>
              <button
                type="submit"
                className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
              >
                Save Question
              </button>
            </form>
          </section>

          <section className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 shadow-xs">
            <h2 className="font-display text-lg font-bold text-brand-navy">
              Create Cohort Assessment
            </h2>
            <form onSubmit={handleCreateTest} className="mt-4 space-y-3">
              <input
                type="text"
                required
                placeholder="Assessment title (e.g., CSBS Batch 2027 Drive 1)"
                value={tTitle}
                onChange={(e) => setTTitle(e.target.value)}
                className="w-full rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
              />
              <div className="grid grid-cols-2 gap-3">
                <input
                  type="text"
                  required
                  placeholder="Department (CSBS, CSE, ALL)"
                  value={tDepartment}
                  onChange={(e) => setTDepartment(e.target.value)}
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                />
                <input
                  type="text"
                  placeholder="Passing Year (e.g., 2027)"
                  value={tPassingYear}
                  onChange={(e) => setTPassingYear(e.target.value)}
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                />
              </div>
              <div className="grid grid-cols-3 gap-3">
                <select
                  value={tAssignmentMode}
                  onChange={(e) =>
                    setTAssignmentMode(e.target.value as AssignmentMode)
                  }
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-2.5 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                >
                  <option value="DEPARTMENT">Cohort / Dept</option>
                  <option value="ASSIGNED_ONLY">Assigned Emails</option>
                </select>
                <input
                  type="number"
                  min={1}
                  max={240}
                  value={tDurationMinutes}
                  onChange={(e) =>
                    setTDurationMinutes(
                      Number.parseInt(e.target.value, 10) || 30
                    )
                  }
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                  aria-label="Duration in minutes"
                />
                <input
                  type="number"
                  min={1}
                  max={10}
                  value={tMaxStrikes}
                  onChange={(e) =>
                    setTMaxStrikes(Number.parseInt(e.target.value, 10) || 3)
                  }
                  className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                  aria-label="Max strikes"
                />
              </div>
              <label className="flex items-center gap-2 text-xs text-brand-navy">
                <input
                  type="checkbox"
                  checked={tProctoringRequired}
                  onChange={(e) => setTProctoringRequired(e.target.checked)}
                  className="accent-brand-deep-teal"
                />
                <span>Require AI-Proctoring (webcam + fullscreen + worker)</span>
              </label>

              <div className="max-h-36 space-y-1.5 overflow-y-auto rounded-md border border-brand-navy-20 bg-brand-mist p-2.5">
                <p className="text-xs font-medium text-brand-navy">
                  Select Questions ({selectedQuestionIds.length} selected):
                </p>
                {questions.length === 0 ? (
                  <p className="text-xs text-brand-slate">
                    Add questions first to build a test.
                  </p>
                ) : (
                  questions.map((q) => (
                    <label
                      key={q.id}
                      className="flex items-center gap-2 text-xs text-brand-navy"
                    >
                      <input
                        type="checkbox"
                        checked={selectedQuestionIds.includes(q.id)}
                        onChange={() => toggleQuestionSelection(q.id)}
                        className="accent-brand-deep-teal"
                      />
                      <span className="truncate">
                        {q.title} ({q.category} · {q.marks}m)
                      </span>
                    </label>
                  ))
                )}
              </div>

              <button
                type="submit"
                className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
              >
                Create Draft Test
              </button>
            </form>
          </section>
        </div>

        <section className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 shadow-xs">
          <h2 className="font-display text-lg font-bold text-brand-navy">
            Assessments ({tests.length})
          </h2>
          <div className="mt-4 space-y-3">
            {tests.map((test) => (
              <div
                key={test.id}
                className="flex flex-wrap items-center justify-between gap-4 rounded-lg border border-brand-navy-20 p-4"
              >
                <div>
                  <h3 className="text-sm font-semibold text-brand-navy">
                    {test.title}
                  </h3>
                  <p className="mt-0.5 text-xs text-brand-slate">
                    {test.department}
                    {test.targetPassingYear
                      ? ` · Batch ${test.targetPassingYear}`
                      : ""}{" "}
                    · {test.assignmentMode} · {test.questionCount} questions ·{" "}
                    {test.durationMinutes}m · Status: {test.status}
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  {test.status === "DRAFT" && (
                    <button
                      type="button"
                      onClick={() => void handlePublishTest(test.id)}
                      className="rounded-md bg-brand-deep-teal px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy"
                    >
                      Publish
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => void handleLoadAttempts(test.id)}
                    className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-xs font-medium text-brand-navy hover:bg-brand-mist"
                  >
                    View Attempts
                  </button>
                </div>
              </div>
            ))}
          </div>

          {selectedTestId && (
            <div className="mt-6 border-t border-brand-navy-20 pt-5">
              <div className="mb-4 flex flex-wrap items-center gap-2">
                <input
                  type="text"
                  value={assignEmailsRaw}
                  onChange={(e) => setAssignEmailsRaw(e.target.value)}
                  placeholder="Assign candidate emails (comma separated)..."
                  className="min-w-64 flex-1 rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-xs text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
                />
                <button
                  type="button"
                  onClick={() => void handleAssignCandidates(selectedTestId)}
                  className="rounded-md bg-brand-navy px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80"
                >
                  Assign Emails
                </button>
              </div>

              <h3 className="text-sm font-semibold text-brand-navy">
                Attempts ({attempts.length})
              </h3>
              {attempts.length === 0 ? (
                <p className="mt-2 text-xs text-brand-slate">
                  No attempts recorded yet for this assessment.
                </p>
              ) : (
                <div className="mt-2 overflow-x-auto">
                  <table className="min-w-full divide-y divide-brand-navy-20 text-left text-xs">
                    <thead>
                      <tr className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                        <th className="py-2 pr-3">Student</th>
                        <th className="py-2 pr-3">Cohort</th>
                        <th className="py-2 pr-3">Status</th>
                        <th className="py-2 pr-3">Score</th>
                        <th className="py-2 pr-3">Strikes</th>
                        <th className="py-2 text-right">Proctoring</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-brand-navy-10">
                      {attempts.map((a) => (
                        <tr key={a.attemptId}>
                          <td className="py-2 pr-3 font-mono text-brand-navy">
                            {a.studentEmail}
                          </td>
                          <td className="py-2 pr-3 text-brand-slate">
                            {a.studentDepartment}
                            {a.studentPassingYear
                              ? ` · ${a.studentPassingYear}`
                              : ""}
                          </td>
                          <td className="py-2 pr-3 text-brand-navy">{a.status}</td>
                          <td className="py-2 pr-3 text-brand-navy">
                            {a.rawScore}/{a.maxScore} ({a.percentage}%)
                          </td>
                          <td className="py-2 pr-3 text-brand-navy">{a.strikeCount}</td>
                          <td className="py-2 text-right">
                            <button
                              type="button"
                              onClick={() => void handleLoadReport(a.attemptId)}
                              className="font-medium text-brand-deep-teal underline"
                            >
                              Inspect Report
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}

              {report && (
                <div className="mt-4 rounded-lg border border-brand-navy-20 bg-brand-mist p-4 text-xs">
                  <h4 className="font-semibold text-brand-navy">
                    Proctoring Report: {report.studentEmail} ({report.status})
                  </h4>
                  <p className="mt-1 text-brand-slate">
                    Strikes: {report.strikeCount}/{report.maxStrikes} · Events:{" "}
                    {report.events.length}
                  </p>
                  <ul className="mt-2 space-y-1">
                    {report.events.map((ev) => (
                      <li key={ev.id} className="text-brand-navy">
                        [{ev.severity}] {ev.eventType} — {ev.detail}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
          )}
        </section>
      </main>

      <BrandFooter />
    </div>
  );
}
