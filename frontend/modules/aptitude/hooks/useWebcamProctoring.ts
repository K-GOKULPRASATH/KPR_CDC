"use client";

import { useCallback, useEffect, useRef, useState } from "react";
import type {
  ProctoringEventType,
  ProctoringSeverity,
} from "@/modules/aptitude/types/aptitude.types";
import type { ProctoringWorkerOutput } from "@/modules/aptitude/workers/proctoring.worker";

export interface WebcamViolationEvent {
  eventType: ProctoringEventType;
  severity: ProctoringSeverity;
  detail: string;
  metadata: Record<string, unknown>;
}

export interface RoomScanSnapshot {
  framesEvaluated: number;
  validFrames: number;
  personCount: number;
  faceCount: number;
  phoneDetected: boolean;
}

export interface UseWebcamProctoringOptions {
  active: boolean;
  intervalMs?: number;
  enableAudioMonitor?: boolean;
  onFrameAnalyzed?: (snapshot: {
    personCount: number;
    faceCount: number;
    phoneDetected: boolean;
  }) => void;
  onViolation?: (violation: WebcamViolationEvent) => void;
}

const AUDIO_LEVEL_THRESHOLD = 38;
const AUDIO_COOLDOWN_MS = 6000;
const VIOLATION_COOLDOWN_MS = 4000;

/**
 * Manages camera/microphone capture, a single lazy TF.js Web Worker instance,
 * and Web Audio RMS noise monitoring with deterministic resource cleanup.
 */
export function useWebcamProctoring({
  active,
  intervalMs = 3000,
  enableAudioMonitor = true,
  onFrameAnalyzed,
  onViolation,
}: UseWebcamProctoringOptions) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const workerRef = useRef<Worker | null>(null);
  const audioCtxRef = useRef<AudioContext | null>(null);
  const lastAudioStrikeAtRef = useRef(0);
  const lastViolationAtRef = useRef<Record<string, number>>({});

  const onFrameRef = useRef(onFrameAnalyzed);
  const onViolationRef = useRef(onViolation);

  const [modelsReady, setModelsReady] = useState(false);
  const [mediaError, setMediaError] = useState<string | null>(null);
  const [streamReady, setStreamReady] = useState(false);

  useEffect(() => {
    onFrameRef.current = onFrameAnalyzed;
  }, [onFrameAnalyzed]);

  useEffect(() => {
    onViolationRef.current = onViolation;
  }, [onViolation]);

  const stopAllMedia = useCallback(() => {
    if (workerRef.current) {
      workerRef.current.terminate();
      workerRef.current = null;
    }
    if (audioCtxRef.current) {
      void audioCtxRef.current.close().catch(() => undefined);
      audioCtxRef.current = null;
    }
    if (streamRef.current) {
      for (const track of streamRef.current.getTracks()) {
        track.stop();
      }
      streamRef.current = null;
    }
  }, []);

  useEffect(() => {
    if (!active) {
      return;
    }

    let cancelled = false;
    let frameIntervalId: number | null = null;
    let audioIntervalId: number | null = null;

    async function start() {
      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: { width: 640, height: 480, facingMode: "user" },
          audio: enableAudioMonitor,
        });

        if (cancelled) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }

        streamRef.current = stream;
        if (videoRef.current) {
          videoRef.current.srcObject = stream;
          await videoRef.current.play().catch(() => undefined);
        }
        setMediaError(null);
        setStreamReady(true);

        const worker = new Worker(
          new URL("../workers/proctoring.worker.ts", import.meta.url)
        );
        workerRef.current = worker;

        worker.onmessage = (event: MessageEvent<ProctoringWorkerOutput>) => {
          const msg = event.data;
          if (msg.kind === "MODEL_STATUS") {
            setModelsReady(msg.ready);
            if (!msg.ready && msg.error) {
              setMediaError(msg.error);
            }
            return;
          }

          onFrameRef.current?.({
            personCount: msg.personCount,
            faceCount: msg.faceCount,
            phoneDetected: msg.phoneDetected,
          });

          const now = Date.now();
          for (const v of msg.violations) {
            const last = lastViolationAtRef.current[v.eventType] ?? 0;
            if (now - last < VIOLATION_COOLDOWN_MS) {
              continue;
            }
            lastViolationAtRef.current[v.eventType] = now;
            onViolationRef.current?.({
              eventType: v.eventType,
              severity: "STRIKE",
              detail: v.detail,
              metadata: v.metadata,
            });
          }
        };

        frameIntervalId = window.setInterval(async () => {
          const videoEl = videoRef.current;
          const currentWorker = workerRef.current;
          if (
            !videoEl ||
            !currentWorker ||
            videoEl.readyState < 2 ||
            videoEl.videoWidth === 0
          ) {
            return;
          }
          try {
            const bitmap = await createImageBitmap(videoEl);
            currentWorker.postMessage({ imageBitmap: bitmap }, [bitmap]);
          } catch {
            // Ignore transient frame capture errors while stream is warming up.
          }
        }, intervalMs);

        if (enableAudioMonitor && stream.getAudioTracks().length > 0) {
          const AudioCtx =
            window.AudioContext ||
            (
              window as unknown as {
                webkitAudioContext?: typeof AudioContext;
              }
            ).webkitAudioContext;
          if (AudioCtx) {
            const audioCtx = new AudioCtx();
            audioCtxRef.current = audioCtx;
            const source = audioCtx.createMediaStreamSource(stream);
            const analyser = audioCtx.createAnalyser();
            analyser.fftSize = 256;
            source.connect(analyser);
            const data = new Uint8Array(analyser.frequencyBinCount);

            audioIntervalId = window.setInterval(() => {
              analyser.getByteFrequencyData(data);
              let sum = 0;
              for (let i = 0; i < data.length; i++) {
                sum += data[i];
              }
              const average = data.length > 0 ? sum / data.length : 0;
              const now = Date.now();
              if (
                average > AUDIO_LEVEL_THRESHOLD &&
                now - lastAudioStrikeAtRef.current > AUDIO_COOLDOWN_MS
              ) {
                lastAudioStrikeAtRef.current = now;
                onViolationRef.current?.({
                  eventType: "NOISE_DETECTED",
                  severity: "WARNING",
                  detail: "Sustained background audio detected.",
                  metadata: {
                    source: "audio-analyser",
                    audioAverageLevel: Math.round(average * 10) / 10,
                  },
                });
              }
            }, 1500);
          }
        }
      } catch (error) {
        if (!cancelled) {
          setMediaError(
            error instanceof Error
              ? error.message
              : "Camera and microphone permissions are required."
          );
          setStreamReady(false);
        }
      }
    }

    void start();

    return () => {
      cancelled = true;
      if (frameIntervalId !== null) window.clearInterval(frameIntervalId);
      if (audioIntervalId !== null) window.clearInterval(audioIntervalId);
      stopAllMedia();
    };
  }, [active, enableAudioMonitor, intervalMs, stopAllMedia]);

  return {
    videoRef,
    modelsReady: active && modelsReady,
    streamReady: active && streamReady,
    mediaError: active ? mediaError : null,
    stopAllMedia,
  };
}
