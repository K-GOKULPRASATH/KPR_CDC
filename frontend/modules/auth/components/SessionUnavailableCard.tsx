"use client";

import { useId, useState } from "react";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";

export interface SessionUnavailableCardProps {
  message: string;
  onRetry: () => Promise<void>;
  onLogout: () => Promise<void>;
  headingAs?: "h1" | "h2";
  className?: string;
}

/**
 * Accessible, brand-neutral alert card displayed when session hydration fails
 * due to a transient upstream or network error (e.g. 502/503), offering both
 * retry and sign-out recovery actions.
 */
export function SessionUnavailableCard({
  message,
  onRetry,
  onLogout,
  headingAs = "h2",
  className = "",
}: SessionUnavailableCardProps) {
  const headingId = useId();
  const [isRetrying, setIsRetrying] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const HeadingTag = headingAs;
  const isBusy = isRetrying || isLoggingOut;

  async function handleRetry() {
    if (isBusy) {
      return;
    }
    setIsRetrying(true);
    try {
      await onRetry();
    } finally {
      setIsRetrying(false);
    }
  }

  async function handleLogout() {
    if (isBusy) {
      return;
    }
    setIsLoggingOut(true);
    try {
      await onLogout();
    } catch {
      // AuthProvider.logout clears client state and navigates even if the request fails.
    } finally {
      setIsLoggingOut(false);
    }
  }

  return (
    <section
      role="alert"
      aria-live="assertive"
      aria-labelledby={headingId}
      className={`rounded-xl border border-slate-200 bg-white p-6 shadow-xs ${className}`.trim()}
    >
      <HeadingTag
        id={headingId}
        className="text-lg font-semibold text-slate-900"
      >
        Service temporarily unavailable
      </HeadingTag>
      <p className="mt-2 text-sm leading-relaxed text-slate-600">{message}</p>

      <div className="mt-5 flex flex-wrap items-center justify-center gap-3">
        <button
          type="button"
          onClick={handleRetry}
          disabled={isBusy}
          aria-busy={isRetrying}
          className="inline-flex items-center justify-center gap-2 rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white shadow-xs transition-colors hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {isRetrying ? (
            <>
              <SpinnerIcon />
              <span>Retrying session...</span>
            </>
          ) : (
            <span>Retry session</span>
          )}
        </button>

        <button
          type="button"
          onClick={handleLogout}
          disabled={isBusy}
          aria-busy={isLoggingOut}
          className="inline-flex items-center justify-center gap-2 rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 shadow-xs transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {isLoggingOut ? (
            <>
              <SpinnerIcon />
              <span>Signing out...</span>
            </>
          ) : (
            <span>Sign out</span>
          )}
        </button>
      </div>
    </section>
  );
}
