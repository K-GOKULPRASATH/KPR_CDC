"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { aptitudeService } from "@/modules/aptitude/services/aptitudeService";
import type {
  AttemptResultResponse,
  AttemptSessionResponse,
  ProctoringEventType,
  ProctoringSeverity,
  StudentTestDetailResponse,
} from "@/modules/aptitude/types/aptitude.types";

export type ExamStage =
  | "LOADING"
  | "CONSENT"
  | "SYSTEM_CHECK"
  | "ROOM_SCAN"
  | "READY_TO_START"
  | "EXAM_ACTIVE"
  | "SUBMITTED"
  | "ELIMINATED"
  | "ERROR";

export function useAptitudeAttempt(testId: string) {
  const [stage, setStage] = useState<ExamStage>("LOADING");
  const [testDetail, setTestDetail] =
    useState<StudentTestDetailResponse | null>(null);
  const [session, setSession] = useState<AttemptSessionResponse | null>(null);
  const [result, setResult] = useState<AttemptResultResponse | null>(null);
  const [answers, setAnswers] = useState<Record<string, number | null>>({});
  const [strikeCount, setStrikeCount] = useState<number>(0);
  const [lastAlert, setLastAlert] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isBusy, setIsBusy] = useState<boolean>(false);

  const [consentAccepted, setConsentAccepted] = useState(false);
  const [systemCheckPassed, setSystemCheckPassed] = useState(false);
  const [roomScanPassed, setRoomScanPassed] = useState(false);

  useEffect(() => {
    let cancelled = false;

    aptitudeService
      .getTestDetail(testId)
      .then(async (detail) => {
        if (cancelled) return;
        setTestDetail(detail);

        if (
          detail.attemptId &&
          detail.attemptStatus &&
          detail.attemptStatus !== "IN_PROGRESS"
        ) {
          const existingResult = await aptitudeService.getAttemptResult(
            detail.attemptId
          );
          if (!cancelled) {
            setResult(existingResult);
            setStage(
              existingResult.status === "ELIMINATED"
                ? "ELIMINATED"
                : "SUBMITTED"
            );
          }
          return;
        }

        setStage(detail.proctoringRequired ? "CONSENT" : "READY_TO_START");
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setErrorMessage(
            error instanceof ApiError
              ? error.detail
              : "Unable to load assessment details."
          );
          setStage("ERROR");
        }
      });

    return () => {
      cancelled = true;
    };
  }, [testId]);

  const startAttempt = useCallback(async () => {
    if (isBusy || !testDetail) return;
    setIsBusy(true);
    setErrorMessage(null);

    try {
      const started = await aptitudeService.startOrResumeAttempt(testId, {
        consentAccepted: testDetail.proctoringRequired ? consentAccepted : true,
        systemCheckPassed: testDetail.proctoringRequired
          ? systemCheckPassed
          : true,
        roomScanPassed: testDetail.proctoringRequired ? roomScanPassed : true,
      });

      const restoredAnswers: Record<string, number | null> = {};
      for (const saved of started.savedAnswers) {
        restoredAnswers[saved.questionId] = saved.selectedOptionIndex;
      }

      setSession(started);
      setAnswers(restoredAnswers);
      setStrikeCount(started.strikeCount);
      setStage("EXAM_ACTIVE");
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to start assessment attempt."
      );
    } finally {
      setIsBusy(false);
    }
  }, [
    consentAccepted,
    isBusy,
    roomScanPassed,
    systemCheckPassed,
    testDetail,
    testId,
  ]);

  const selectAnswer = useCallback(
    async (questionId: string, selectedOptionIndex: number | null) => {
      if (!session) return;
      setAnswers((prev) => ({ ...prev, [questionId]: selectedOptionIndex }));

      try {
        await aptitudeService.saveAnswer(session.attemptId, {
          questionId,
          selectedOptionIndex,
        });
      } catch (error) {
        if (error instanceof ApiError && error.status === 409) {
          setLastAlert(error.detail);
        }
      }
    },
    [session]
  );

  const submitAttempt = useCallback(async () => {
    if (!session || isBusy) return;
    setIsBusy(true);
    setErrorMessage(null);

    try {
      const finalAnswers = Object.entries(answers).map(
        ([questionId, selectedOptionIndex]) => ({
          questionId,
          selectedOptionIndex,
        })
      );
      const submitted = await aptitudeService.submitAttempt(session.attemptId, {
        finalAnswers,
      });
      setResult(submitted);
      setStage(
        submitted.status === "ELIMINATED" ? "ELIMINATED" : "SUBMITTED"
      );
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to submit assessment."
      );
    } finally {
      setIsBusy(false);
    }
  }, [answers, isBusy, session]);

  const recordViolation = useCallback(
    async (payload: {
      eventType: ProctoringEventType;
      severity: ProctoringSeverity;
      detail: string;
      metadata: Record<string, unknown>;
    }) => {
      if (!session || stage !== "EXAM_ACTIVE") return;
      setLastAlert(payload.detail);

      try {
        const res = await aptitudeService.logProctoringEvent(
          session.attemptId,
          {
            clientEventId: crypto.randomUUID(),
            eventType: payload.eventType,
            severity: payload.severity,
            detail: payload.detail,
            clientTimestamp: new Date().toISOString(),
            metadata: payload.metadata,
          }
        );

        setStrikeCount(res.strikeCount);
        if (res.eliminated) {
          const finalResult = await aptitudeService.getAttemptResult(
            session.attemptId
          );
          setResult(finalResult);
          setStage("ELIMINATED");
        }
      } catch {
        // Transient telemetry network errors should not crash exam UI.
      }
    },
    [session, stage]
  );

  return {
    stage,
    setStage,
    testDetail,
    session,
    result,
    answers,
    strikeCount,
    lastAlert,
    errorMessage,
    isBusy,
    consentAccepted,
    setConsentAccepted,
    systemCheckPassed,
    setSystemCheckPassed,
    roomScanPassed,
    setRoomScanPassed,
    startAttempt,
    selectAnswer,
    submitAttempt,
    recordViolation,
  };
}
