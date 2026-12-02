"use client";

import { useEffect, useRef, useState } from "react";

export interface UseExamTimerOptions {
  expiresAt: string | null;
  enabled: boolean;
  onExpire: () => void;
}

export function formatCountdown(totalSeconds: number): string {
  const safe = Math.max(0, Math.floor(totalSeconds));
  const hours = Math.floor(safe / 3600);
  const minutes = Math.floor((safe % 3600) / 60);
  const seconds = safe % 60;
  if (hours > 0) {
    return `${String(hours).padStart(2, "0")}:${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
  }
  return `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;
}

/**
 * Server-anchored countdown timer driven by `expiresAt` UTC timestamp.
 */
export function useExamTimer({
  expiresAt,
  enabled,
  onExpire,
}: UseExamTimerOptions): number {
  const [remainingSeconds, setRemainingSeconds] = useState<number>(() => {
    if (!expiresAt) return 0;
    return Math.max(0, Math.ceil((Date.parse(expiresAt) - Date.now()) / 1000));
  });

  const expiredNotifiedRef = useRef(false);
  const onExpireRef = useRef(onExpire);

  useEffect(() => {
    onExpireRef.current = onExpire;
  }, [onExpire]);

  useEffect(() => {
    expiredNotifiedRef.current = false;
    if (!expiresAt || !enabled) {
      return;
    }

    const deadlineMs = Date.parse(expiresAt);
    if (Number.isNaN(deadlineMs)) {
      return;
    }

    const tick = () => {
      const next = Math.max(0, Math.ceil((deadlineMs - Date.now()) / 1000));
      setRemainingSeconds(next);
      if (next <= 0 && !expiredNotifiedRef.current) {
        expiredNotifiedRef.current = true;
        onExpireRef.current();
      }
    };

    tick();
    const intervalId = window.setInterval(tick, 1000);
    return () => window.clearInterval(intervalId);
  }, [expiresAt, enabled]);

  return remainingSeconds;
}
