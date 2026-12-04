"use client";

import { useCallback, useState } from "react";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";
import { useWebcamProctoring } from "@/modules/aptitude/hooks/useWebcamProctoring";
import type { ExamStage } from "@/modules/aptitude/hooks/useAptitudeAttempt";
import type { StudentTestDetailResponse } from "@/modules/aptitude/types/aptitude.types";

interface PrecheckWizardProps {
  testDetail: StudentTestDetailResponse;
  stage: ExamStage;
  setStage: (stage: ExamStage) => void;
  consentAccepted: boolean;
  setConsentAccepted: (accepted: boolean) => void;
  systemCheckPassed: boolean;
  setSystemCheckPassed: (passed: boolean) => void;
  roomScanPassed: boolean;
  setRoomScanPassed: (passed: boolean) => void;
  isBusy: boolean;
  errorMessage: string | null;
  onStartExam: () => Promise<void>;
}

const REQUIRED_VALID_SCAN_FRAMES = 3;

export function PrecheckWizard({
  testDetail,
  stage,
  setStage,
  consentAccepted,
  setConsentAccepted,
  systemCheckPassed,
  setSystemCheckPassed,
  roomScanPassed,
  setRoomScanPassed,
  isBusy,
  errorMessage,
  onStartExam,
}: PrecheckWizardProps) {
  const [systemCheckError, setSystemCheckError] = useState<string | null>(null);
  const [validFrames, setValidFrames] = useState(0);
  const [scanFeedback, setScanFeedback] = useState(
    "Center your face in the frame with no mobile phone or extra person visible."
  );

  const handleRoomScanFrame = useCallback(
    (snapshot: {
      personCount: number;
      faceCount: number;
      phoneDetected: boolean;
    }) => {
      if (stage !== "ROOM_SCAN") return;
      if (snapshot.phoneDetected) {
        setValidFrames(0);
        setScanFeedback("Mobile phone detected. Please remove all phones.");
        return;
      }
      if (snapshot.personCount > 1 || snapshot.faceCount > 1) {
        setValidFrames(0);
        setScanFeedback("Multiple people detected. Ensure you are alone.");
        return;
      }
      if (snapshot.faceCount !== 1) {
        setValidFrames(0);
        setScanFeedback("Face not clearly visible. Look directly at camera.");
        return;
      }

      setValidFrames((prev) => {
        const next = prev + 1;
        if (next >= REQUIRED_VALID_SCAN_FRAMES) {
          setRoomScanPassed(true);
          setScanFeedback("Room scan verified. Ready to begin assessment.");
        } else {
          setScanFeedback(
            `Hold steady... verified frame ${next} of ${REQUIRED_VALID_SCAN_FRAMES}.`
          );
        }
        return next;
      });
    },
    [setRoomScanPassed, stage]
  );

  const {
    videoRef: webcamVideoRef,
    modelsReady: webcamModelsReady,
    mediaError: webcamMediaError,
  } = useWebcamProctoring({
    active: stage === "ROOM_SCAN",
    intervalMs: 1000,
    enableAudioMonitor: false,
    onFrameAnalyzed: handleRoomScanFrame,
  });

  async function runSystemChecks() {
    setSystemCheckError(null);
    try {
      const screenInfo = window.screen as Screen & { isExtended?: boolean };
      if (screenInfo.isExtended) {
        setSystemCheckError(
          "Multiple displays detected. Disconnect secondary monitors before proceeding."
        );
        return;
      }

      const media = await navigator.mediaDevices.getUserMedia({
        video: true,
        audio: true,
      });
      media.getTracks().forEach((track) => track.stop());

      if (document.documentElement.requestFullscreen && !document.fullscreenElement) {
        await document.documentElement.requestFullscreen().catch(() => undefined);
      }

      setSystemCheckPassed(true);
      setStage("ROOM_SCAN");
    } catch (error) {
      setSystemCheckError(
        error instanceof Error
          ? error.message
          : "Camera, microphone, and fullscreen permissions are required."
      );
    }
  }

  return (
    <div className="mx-auto max-w-2xl rounded-xl border border-brand-navy-20 border-t-4 border-t-brand-navy bg-brand-white p-6 shadow-xs">
      <div className="border-b border-brand-navy-10 pb-4">
        <h1 className="font-display text-xl font-bold tracking-[-0.01em] text-brand-navy">
          {testDetail.title}
        </h1>
        <p className="mt-1 text-sm text-brand-slate">
          {testDetail.durationMinutes} minutes · {testDetail.questionCount}{" "}
          questions · Max Strikes: {testDetail.maxStrikes}
        </p>
      </div>

      {errorMessage && (
        <div
          role="alert"
          className="mt-4 rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-3 py-2 text-sm font-medium text-brand-navy"
        >
          {errorMessage}
        </div>
      )}

      {stage === "READY_TO_START" && (
        <div className="mt-5 space-y-4">
          <p className="text-sm text-brand-slate">
            This assessment does not require webcam proctoring. Ensure a stable
            connection before starting your {testDetail.durationMinutes}-minute
            timer.
          </p>
          <button
            type="button"
            disabled={isBusy}
            onClick={() => void onStartExam()}
            className="inline-flex items-center gap-2 rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal disabled:opacity-60"
          >
            {isBusy ? <SpinnerIcon /> : null}
            <span>Start Assessment</span>
          </button>
        </div>
      )}

      {stage === "CONSENT" && (
        <div className="mt-5 space-y-4">
          <h2 className="font-display text-base font-bold text-brand-navy">
            Step 1 of 3: AI Proctoring Consent
          </h2>
          <p className="text-sm leading-relaxed text-brand-slate">
            During this assessment, your browser analyzes webcam and microphone
            streams locally using an isolated Web Worker. Video frames are never
            uploaded or stored; only violation metadata and strike counts are
            recorded. Reaching {testDetail.maxStrikes} strikes ends your attempt
            automatically.
          </p>
          <label className="flex items-start gap-2.5 text-sm text-brand-navy">
            <input
              type="checkbox"
              checked={consentAccepted}
              onChange={(e) => setConsentAccepted(e.target.checked)}
              className="mt-1 rounded border-brand-navy-20 accent-brand-deep-teal"
            />
            <span>
              I consent to local browser proctoring monitoring and exam integrity
              rules.
            </span>
          </label>
          <button
            type="button"
            disabled={!consentAccepted}
            onClick={() => setStage("SYSTEM_CHECK")}
            className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal disabled:cursor-not-allowed disabled:opacity-50"
          >
            Continue to System Check
          </button>
        </div>
      )}

      {stage === "SYSTEM_CHECK" && (
        <div className="mt-5 space-y-4">
          <h2 className="font-display text-base font-bold text-brand-navy">
            Step 2 of 3: Hardware &amp; Display Check
          </h2>
          <p className="text-sm text-brand-slate">
            We will verify your camera, microphone, single-display setup, and
            fullscreen capability.
          </p>
          {systemCheckError && (
            <div
              role="alert"
              className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-3 py-2 text-sm font-medium text-brand-navy"
            >
              {systemCheckError}
            </div>
          )}
          <button
            type="button"
            onClick={() => void runSystemChecks()}
            className="rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal"
          >
            {systemCheckPassed ? "Re-run Check" : "Run System Check"}
          </button>
        </div>
      )}

      {stage === "ROOM_SCAN" && (
        <div className="mt-5 space-y-4">
          <h2 className="font-display text-base font-bold text-brand-navy">
            Step 3 of 3: Environment Verification
          </h2>
          <div className="overflow-hidden rounded-lg border border-brand-navy-20 bg-brand-navy">
            <video
              ref={webcamVideoRef}
              autoPlay
              playsInline
              muted
              className="aspect-video w-full object-cover"
            />
          </div>
          {webcamMediaError && (
            <div
              role="alert"
              className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-3 py-2 text-sm font-medium text-brand-navy"
            >
              {webcamMediaError}
            </div>
          )}
          <div className="rounded-md border border-brand-navy-20 bg-brand-mist px-3 py-2 text-xs font-medium text-brand-navy">
            {webcamModelsReady
              ? scanFeedback
              : "Loading local AI vision models in Web Worker..."}
            {validFrames > 0 && !roomScanPassed
              ? ` (${validFrames}/${REQUIRED_VALID_SCAN_FRAMES})`
              : ""}
          </div>
          <div className="flex items-center gap-3">
            <button
              type="button"
              disabled={!roomScanPassed || isBusy}
              onClick={() => void onStartExam()}
              className="inline-flex items-center gap-2 rounded-md bg-brand-deep-teal px-4 py-2 text-sm font-medium text-brand-white hover:bg-brand-navy focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal disabled:cursor-not-allowed disabled:opacity-50"
            >
              {isBusy ? <SpinnerIcon /> : null}
              <span>Begin Timed Exam</span>
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
