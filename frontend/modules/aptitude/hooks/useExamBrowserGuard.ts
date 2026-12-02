"use client";

import { useEffect, useRef } from "react";
import type {
  ProctoringEventType,
  ProctoringSeverity,
} from "@/modules/aptitude/types/aptitude.types";

export interface BrowserGuardViolation {
  eventType: ProctoringEventType;
  severity: ProctoringSeverity;
  detail: string;
  metadata: Record<string, unknown>;
}

export interface UseExamBrowserGuardOptions {
  enabled: boolean;
  onViolation: (violation: BrowserGuardViolation) => void;
}

const SHAKE_THRESHOLD = 18;
const SHAKE_COOLDOWN_MS = 5000;
const VISIBILITY_COOLDOWN_MS = 2000;

/**
 * Monitors browser focus, fullscreen exit, restricted shortcuts/clipboard actions,
 * and accelerometer shakes without breaking keyboard accessibility navigation.
 */
export function useExamBrowserGuard({
  enabled,
  onViolation,
}: UseExamBrowserGuardOptions): void {
  const onViolationRef = useRef(onViolation);
  const lastShakeAtRef = useRef(0);
  const lastVisibilityAtRef = useRef(0);

  useEffect(() => {
    onViolationRef.current = onViolation;
  }, [onViolation]);

  useEffect(() => {
    if (!enabled) {
      return;
    }

    const emit = (violation: BrowserGuardViolation) => {
      onViolationRef.current(violation);
    };

    const handleVisibilityChange = () => {
      if (!document.hidden) return;
      const now = Date.now();
      if (now - lastVisibilityAtRef.current < VISIBILITY_COOLDOWN_MS) return;
      lastVisibilityAtRef.current = now;
      emit({
        eventType: "VISIBILITY_CHANGE",
        severity: "STRIKE",
        detail: "Candidate switched browser tabs or minimized the window.",
        metadata: {
          source: "dom-guard",
          visibilityState: document.visibilityState,
        },
      });
    };

    const handleFullscreenChange = () => {
      if (document.fullscreenElement) return;
      emit({
        eventType: "FULLSCREEN_EXIT",
        severity: "STRIKE",
        detail: "Candidate exited fullscreen mode during the proctored exam.",
        metadata: {
          source: "dom-guard",
          fullscreenActive: false,
        },
      });
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      const restrictedShortcut =
        event.ctrlKey ||
        event.metaKey ||
        event.altKey ||
        event.key === "F12" ||
        event.key === "PrintScreen";

      if (!restrictedShortcut) {
        return;
      }

      event.preventDefault();
      emit({
        eventType: "KEYBOARD_DETECTED",
        severity: "STRIKE",
        detail: `Restricted keyboard shortcut detected (${event.key}).`,
        metadata: {
          source: "dom-guard",
          keyPressed: event.key,
          ctrlKey: event.ctrlKey,
          altKey: event.altKey,
          metaKey: event.metaKey,
        },
      });
    };

    const handleContextMenu = (event: MouseEvent) => {
      event.preventDefault();
      emit({
        eventType: "KEYBOARD_DETECTED",
        severity: "WARNING",
        detail: "Context menu interaction blocked during exam.",
        metadata: { source: "dom-guard", action: "contextmenu" },
      });
    };

    const handleCopyOrPaste = (event: ClipboardEvent) => {
      event.preventDefault();
      emit({
        eventType: "KEYBOARD_DETECTED",
        severity: "WARNING",
        detail: `Clipboard action (${event.type}) blocked during exam.`,
        metadata: { source: "dom-guard", action: event.type },
      });
    };

    const handleDeviceMotion = (event: DeviceMotionEvent) => {
      const acc = event.accelerationIncludingGravity;
      if (!acc) return;
      const magnitude = Math.hypot(acc.x ?? 0, acc.y ?? 0, acc.z ?? 0);
      const now = Date.now();
      if (
        magnitude > SHAKE_THRESHOLD &&
        now - lastShakeAtRef.current > SHAKE_COOLDOWN_MS
      ) {
        lastShakeAtRef.current = now;
        emit({
          eventType: "DEVICE_SHAKE",
          severity: "WARNING",
          detail: "Significant physical device movement detected.",
          metadata: {
            source: "dom-guard",
            magnitude: Math.round(magnitude * 10) / 10,
          },
        });
      }
    };

    document.addEventListener("visibilitychange", handleVisibilityChange);
    document.addEventListener("fullscreenchange", handleFullscreenChange);
    document.addEventListener("keydown", handleKeyDown);
    document.addEventListener("contextmenu", handleContextMenu);
    document.addEventListener("copy", handleCopyOrPaste);
    document.addEventListener("paste", handleCopyOrPaste);
    window.addEventListener("devicemotion", handleDeviceMotion);

    return () => {
      document.removeEventListener("visibilitychange", handleVisibilityChange);
      document.removeEventListener("fullscreenchange", handleFullscreenChange);
      document.removeEventListener("keydown", handleKeyDown);
      document.removeEventListener("contextmenu", handleContextMenu);
      document.removeEventListener("copy", handleCopyOrPaste);
      document.removeEventListener("paste", handleCopyOrPaste);
      window.removeEventListener("devicemotion", handleDeviceMotion);
    };
  }, [enabled]);
}
