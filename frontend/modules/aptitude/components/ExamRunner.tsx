"use client";

import { useState } from "react";
import Link from "next/link";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { useAptitudeAttempt } from "@/modules/aptitude/hooks/useAptitudeAttempt";
import { useExamBrowserGuard } from "@/modules/aptitude/hooks/useExamBrowserGuard";
import {
  formatCountdown,
  useExamTimer,
} from "@/modules/aptitude/hooks/useExamTimer";
import { useWebcamProctoring } from "@/modules/aptitude/hooks/useWebcamProctoring";
import { AttemptResultView } from "@/modules/aptitude/components/AttemptResultView";
import { PrecheckWizard } from "@/modules/aptitude/components/PrecheckWizard";

interface ExamRunnerProps {
  testId: string;
}

export function ExamRunner({ testId }: ExamRunnerProps) {
  const attempt = useAptitudeAttempt(testId);
  const [currentIndex, setCurrentIndex] = useState(0);

  const isExamActive = attempt.stage === "EXAM_ACTIVE";
  const proctoringActive =
    isExamActive && Boolean(attempt.session?.proctoringRequired);

  const remainingSeconds = useExamTimer({
    expiresAt: attempt.session?.expiresAt ?? null,
    enabled: isExamActive,
    onExpire: () => {
      void attempt.submitAttempt();
    },
  });

  useExamBrowserGuard({
    enabled: proctoringActive,
    onViolation: (violation) => {
      void attempt.recordViolation(violation);
    },
  });

  const { videoRef: webcamVideoRef, mediaError: webcamMediaError } =
    useWebcamProctoring({
      active: proctoringActive,
      intervalMs: 3000,
      enableAudioMonitor: true,
      onViolation: (violation) => {
        void attempt.recordViolation(violation);
      },
    });

  if (attempt.stage === "LOADING") {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <div className="mx-auto flex max-w-4xl items-center gap-3 rounded-lg border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs">
          <SpinnerIcon />
          <span>Loading assessment...</span>
        </div>
      </div>
    );
  }

  if (attempt.stage === "ERROR") {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <div className="mx-auto max-w-md rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          <h1 className="text-base font-semibold text-slate-900">
            Assessment Unavailable
          </h1>
          <p className="mt-2 text-sm text-red-700">
            {attempt.errorMessage ?? "Unable to load this assessment."}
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

  if (
    (attempt.stage === "SUBMITTED" || attempt.stage === "ELIMINATED") &&
    attempt.result
  ) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-12">
        <AttemptResultView result={attempt.result} />
      </div>
    );
  }

  if (attempt.stage !== "EXAM_ACTIVE" && attempt.testDetail) {
    return (
      <div className="min-h-screen bg-slate-50 px-6 py-10">
        <PrecheckWizard
          testDetail={attempt.testDetail}
          stage={attempt.stage}
          setStage={attempt.setStage}
          consentAccepted={attempt.consentAccepted}
          setConsentAccepted={attempt.setConsentAccepted}
          systemCheckPassed={attempt.systemCheckPassed}
          setSystemCheckPassed={attempt.setSystemCheckPassed}
          roomScanPassed={attempt.roomScanPassed}
          setRoomScanPassed={attempt.setRoomScanPassed}
          isBusy={attempt.isBusy}
          errorMessage={attempt.errorMessage}
          onStartExam={attempt.startAttempt}
        />
      </div>
    );
  }

  const session = attempt.session;
  if (!session || session.questions.length === 0) {
    return null;
  }

  const safeIndex = Math.min(currentIndex, session.questions.length - 1);
  const activeQuestion = session.questions[safeIndex];
  const selectedOption = attempt.answers[activeQuestion.questionId] ?? null;

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-3">
          <div>
            <h1 className="text-sm font-semibold text-slate-900">
              {session.testTitle}
            </h1>
            <p className="text-xs text-slate-500">
              Question {safeIndex + 1} of {session.questions.length}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <span
              aria-live="polite"
              className={
                remainingSeconds <= 60
                  ? "rounded-md border border-red-200 bg-red-50 px-3 py-1 font-mono text-sm font-semibold text-red-800"
                  : "rounded-md border border-slate-200 bg-slate-100 px-3 py-1 font-mono text-sm font-semibold text-slate-900"
              }
            >
              {formatCountdown(remainingSeconds)}
            </span>

            {session.proctoringRequired && (
              <span className="rounded-md border border-amber-200 bg-amber-50 px-3 py-1 text-xs font-semibold text-amber-900">
                Strikes: {attempt.strikeCount} / {session.maxStrikes}
              </span>
            )}

            <button
              type="button"
              disabled={attempt.isBusy}
              onClick={() => void attempt.submitAttempt()}
              className="rounded-md bg-slate-900 px-4 py-1.5 text-sm font-medium text-white hover:bg-slate-800 disabled:opacity-60"
            >
              {attempt.isBusy ? "Submitting..." : "Submit Exam"}
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto grid max-w-6xl gap-6 px-6 py-6 lg:grid-cols-[1fr_280px]">
        <section className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs">
          {attempt.lastAlert && (
            <div
              role="alert"
              className="mb-4 rounded-md border border-amber-200 bg-amber-50 px-3 py-2 text-xs font-medium text-amber-900"
            >
              Proctoring notice: {attempt.lastAlert}
            </div>
          )}

          {attempt.errorMessage && (
            <div
              role="alert"
              className="mb-4 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-800"
            >
              {attempt.errorMessage}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-3">
            <h2 className="text-base font-semibold text-slate-900">
              {activeQuestion.title}
            </h2>
            <span className="text-xs text-slate-500">
              {activeQuestion.marks} mark(s)
              {activeQuestion.negativeMarks > 0
                ? ` · -${activeQuestion.negativeMarks} negative`
                : ""}
            </span>
          </div>

          <p className="mt-4 whitespace-pre-wrap text-sm leading-relaxed text-slate-800">
            {activeQuestion.prompt}
          </p>

          <fieldset className="mt-5 space-y-2.5">
            <legend className="sr-only">Answer choices</legend>
            {activeQuestion.options.map((opt) => {
              const isSelected = selectedOption === opt.index;
              return (
                <label
                  key={opt.index}
                  className={
                    isSelected
                      ? "flex cursor-pointer items-center gap-3 rounded-lg border border-slate-900 bg-slate-50 px-4 py-3 text-sm font-medium text-slate-900"
                      : "flex cursor-pointer items-center gap-3 rounded-lg border border-slate-200 bg-white px-4 py-3 text-sm text-slate-700 hover:bg-slate-50"
                  }
                >
                  <input
                    type="radio"
                    name={`question-${activeQuestion.questionId}`}
                    checked={isSelected}
                    onChange={() =>
                      void attempt.selectAnswer(
                        activeQuestion.questionId,
                        opt.index
                      )
                    }
                    className="h-4 w-4 border-slate-300 text-slate-900"
                  />
                  <span>{opt.text}</span>
                </label>
              );
            })}
          </fieldset>

          <div className="mt-6 flex items-center justify-between border-t border-slate-100 pt-4">
            <button
              type="button"
              onClick={() =>
                void attempt.selectAnswer(activeQuestion.questionId, null)
              }
              className="text-xs font-medium text-slate-500 hover:text-slate-800"
            >
              Clear selection
            </button>

            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={safeIndex === 0}
                onClick={() => setCurrentIndex((i) => Math.max(0, i - 1))}
                className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100 disabled:opacity-50"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={safeIndex >= session.questions.length - 1}
                onClick={() =>
                  setCurrentIndex((i) =>
                    Math.min(session.questions.length - 1, i + 1)
                  )
                }
                className="rounded-md bg-slate-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-slate-800 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        </section>

        <aside className="space-y-4">
          {session.proctoringRequired && (
            <div className="rounded-xl border border-slate-200 bg-white p-3 shadow-xs">
              <p className="mb-2 text-xs font-semibold text-slate-700">
                Live Proctoring Feed
              </p>
              <div className="overflow-hidden rounded-lg bg-slate-950">
                <video
                  ref={webcamVideoRef}
                  autoPlay
                  playsInline
                  muted
                  className="aspect-video w-full object-cover"
                />
              </div>
              {webcamMediaError && (
                <p className="mt-2 text-xs text-red-700">{webcamMediaError}</p>
              )}
            </div>
          )}

          <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-xs">
            <h2 className="mb-3 text-xs font-semibold uppercase tracking-wider text-slate-500">
              Questions
            </h2>
            <div className="grid grid-cols-5 gap-2">
              {session.questions.map((q, idx) => {
                const answered =
                  attempt.answers[q.questionId] !== undefined &&
                  attempt.answers[q.questionId] !== null;
                const active = idx === safeIndex;
                return (
                  <button
                    key={q.questionId}
                    type="button"
                    onClick={() => setCurrentIndex(idx)}
                    className={
                      active
                        ? "rounded-md border border-slate-900 bg-slate-900 py-1.5 text-xs font-semibold text-white"
                        : answered
                          ? "rounded-md border border-emerald-300 bg-emerald-50 py-1.5 text-xs font-semibold text-emerald-900"
                          : "rounded-md border border-slate-200 bg-white py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-100"
                    }
                  >
                    {idx + 1}
                  </button>
                );
              })}
            </div>
          </div>
        </aside>
      </main>
    </div>
  );
}
