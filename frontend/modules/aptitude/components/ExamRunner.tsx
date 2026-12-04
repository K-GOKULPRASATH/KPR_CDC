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
      <div className="min-h-screen bg-brand-mist px-6 py-12">
        <div className="mx-auto flex max-w-4xl items-center gap-3 rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs">
          <SpinnerIcon />
          <span>Loading assessment...</span>
        </div>
      </div>
    );
  }

  if (attempt.stage === "ERROR") {
    return (
      <div className="min-h-screen bg-brand-mist px-6 py-12">
        <div className="mx-auto max-w-md rounded-xl border border-brand-navy-20 border-t-4 border-t-brand-maroon bg-brand-white p-6 shadow-xs">
          <h1 className="font-display text-base font-bold text-brand-navy">
            Assessment Unavailable
          </h1>
          <p className="mt-2 text-sm font-medium text-brand-maroon">
            {attempt.errorMessage ?? "Unable to load this assessment."}
          </p>
          <Link
            href="/aptitude"
            className="mt-4 inline-flex rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80"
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
      <div className="min-h-screen bg-brand-mist px-6 py-12">
        <AttemptResultView result={attempt.result} />
      </div>
    );
  }

  if (attempt.stage !== "EXAM_ACTIVE" && attempt.testDetail) {
    return (
      <div className="min-h-screen bg-brand-mist px-6 py-10">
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
    <div className="min-h-screen bg-brand-mist text-brand-navy">
      <header className="border-b-2 border-brand-foil-gold bg-brand-navy text-brand-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-4 px-6 py-3">
          <div>
            <h1 className="font-display text-base font-bold text-brand-white">
              {session.testTitle}
            </h1>
            <p className="text-xs text-brand-foil-silver">
              Question {safeIndex + 1} of {session.questions.length}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <span
              aria-live="polite"
              className={
                remainingSeconds <= 60
                  ? "rounded-md border border-brand-maroon bg-brand-maroon px-3 py-1 font-mono text-sm font-semibold text-brand-white"
                  : "rounded-md border border-brand-foil-silver/40 bg-brand-navy-80 px-3 py-1 font-mono text-sm font-semibold text-brand-white"
              }
            >
              {formatCountdown(remainingSeconds)}
            </span>

            {session.proctoringRequired && (
              <span className="rounded-md border border-brand-foil-gold/40 bg-brand-navy px-3 py-1 text-xs font-semibold text-brand-foil-gold">
                Strikes: {attempt.strikeCount} / {session.maxStrikes}
              </span>
            )}

            <button
              type="button"
              disabled={attempt.isBusy}
              onClick={() => void attempt.submitAttempt()}
              className="rounded-md bg-brand-deep-teal px-4 py-1.5 text-sm font-medium text-brand-white hover:bg-brand-navy-80 disabled:opacity-60"
            >
              {attempt.isBusy ? "Submitting..." : "Submit Exam"}
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto grid max-w-6xl gap-6 px-6 py-6 lg:grid-cols-[1fr_280px]">
        <section className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 shadow-xs">
          {attempt.lastAlert && (
            <div
              role="alert"
              className="mb-4 rounded-md border border-brand-earth-brown/30 bg-brand-earth-brown-15 px-3 py-2 text-xs font-medium text-brand-navy"
            >
              Proctoring notice: {attempt.lastAlert}
            </div>
          )}

          {attempt.errorMessage && (
            <div
              role="alert"
              className="mb-4 rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-3 py-2 text-xs font-medium text-brand-navy"
            >
              {attempt.errorMessage}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-brand-navy-10 pb-3">
            <h2 className="font-display text-base font-bold text-brand-navy">
              {activeQuestion.title}
            </h2>
            <span className="text-xs text-brand-slate">
              {activeQuestion.marks} mark(s)
              {activeQuestion.negativeMarks > 0
                ? ` · -${activeQuestion.negativeMarks} negative`
                : ""}
            </span>
          </div>

          <p className="mt-4 whitespace-pre-wrap text-sm leading-relaxed text-brand-navy">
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
                      ? "flex cursor-pointer items-center gap-3 rounded-lg border border-brand-navy bg-brand-deep-teal-15 px-4 py-3 text-sm font-medium text-brand-navy"
                      : "flex cursor-pointer items-center gap-3 rounded-lg border border-brand-navy-20 bg-brand-white px-4 py-3 text-sm text-brand-navy hover:bg-brand-mist"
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
                    className="h-4 w-4 border-brand-navy-40 accent-brand-deep-teal"
                  />
                  <span>{opt.text}</span>
                </label>
              );
            })}
          </fieldset>

          <div className="mt-6 flex items-center justify-between border-t border-brand-navy-10 pt-4">
            <button
              type="button"
              onClick={() =>
                void attempt.selectAnswer(activeQuestion.questionId, null)
              }
              className="text-xs font-medium text-brand-slate hover:text-brand-navy"
            >
              Clear selection
            </button>

            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={safeIndex === 0}
                onClick={() => setCurrentIndex((i) => Math.max(0, i - 1))}
                className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-xs font-medium text-brand-navy hover:bg-brand-mist disabled:opacity-50"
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
                className="rounded-md bg-brand-navy px-3 py-1.5 text-xs font-medium text-brand-white hover:bg-brand-navy-80 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        </section>

        <aside className="space-y-4">
          {session.proctoringRequired && (
            <div className="rounded-xl border border-brand-navy-20 bg-brand-white p-3 shadow-xs">
              <p className="mb-2 text-xs font-semibold text-brand-navy">
                Live Proctoring Feed
              </p>
              <div className="overflow-hidden rounded-lg bg-brand-navy">
                <video
                  ref={webcamVideoRef}
                  autoPlay
                  playsInline
                  muted
                  className="aspect-video w-full object-cover"
                />
              </div>
              {webcamMediaError && (
                <p className="mt-2 text-xs font-medium text-brand-maroon">{webcamMediaError}</p>
              )}
            </div>
          )}

          <div className="rounded-xl border border-brand-navy-20 bg-brand-white p-4 shadow-xs">
            <h2 className="mb-3 text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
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
                    aria-current={active ? "step" : undefined}
                    aria-label={`Question ${idx + 1}${active ? " (current)" : ""}${answered ? " (answered)" : " (unanswered)"}`}
                    className={
                      active
                        ? "rounded-md border-2 border-brand-navy bg-brand-navy py-1.5 text-xs font-semibold text-brand-white"
                        : answered
                          ? "rounded-md border-2 border-brand-deep-teal bg-brand-mint-30 py-1.5 text-xs font-semibold text-brand-navy"
                          : "rounded-md border border-brand-navy-20 bg-brand-white py-1.5 text-xs font-medium text-brand-navy hover:bg-brand-mist"
                    }
                  >
                    <span>{idx + 1}</span>
                    {answered ? (
                      <span aria-hidden="true" className="ml-0.5 text-[10px]">
                        ✓
                      </span>
                    ) : null}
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
