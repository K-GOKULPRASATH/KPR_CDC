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
 * Accessible, KPRIET-branded alert card displayed when session hydration fails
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
      className={`rounded-xl border border-brand-navy-20 border-t-4 border-t-brand-maroon bg-brand-white p-6 shadow-xs ${className}`.trim()}
    >
      <HeadingTag
        id={headingId}
        className="font-display text-lg font-bold tracking-[-0.01em] text-brand-navy"
      >
        Service temporarily unavailable
      </HeadingTag>
      <p className="mt-2 text-sm leading-relaxed text-brand-slate">{message}</p>

      <div className="mt-5 flex flex-wrap items-center justify-center gap-3">
        <button
          type="button"
          onClick={handleRetry}
          disabled={isBusy}
          aria-busy={isRetrying}
          className="inline-flex items-center justify-center gap-2 rounded-md bg-brand-navy px-4 py-2 text-sm font-medium text-brand-white shadow-xs transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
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
          className="inline-flex items-center justify-center gap-2 rounded-md border border-brand-navy-20 bg-brand-white px-4 py-2 text-sm font-medium text-brand-navy shadow-xs transition-colors hover:bg-brand-mist focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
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
