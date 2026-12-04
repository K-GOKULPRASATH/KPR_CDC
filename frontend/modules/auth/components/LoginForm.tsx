"use client";

import { useMemo, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useLoginForm } from "@/modules/auth/hooks/useLoginForm";
import {
  LOGIN_PORTAL_OPTIONS,
  resolveKprietEmail,
} from "@/modules/auth/utils/kprietEmailPolicy";
import {
  AuthCardShell,
  FieldError,
  FormAlert,
  PasswordInput,
  SpinnerIcon,
  getControlClassName,
} from "@/modules/auth/components/AuthFormPrimitives";

/**
 * Accessible, brand-neutral sign-in form with KPRIET identity-type selector
 * and live `@kpriet.ac.in` email pattern recognition.
 */
export function LoginForm() {
  const searchParams = useSearchParams();
  const redirectParam = searchParams.get("redirect");
  const [selectedPortalId, setSelectedPortalId] = useState<string>(
    LOGIN_PORTAL_OPTIONS[0].id
  );

  const {
    values,
    fieldErrors,
    errorMessage,
    isSubmitting,
    setField,
    handleSubmit,
  } = useLoginForm({ redirectTo: redirectParam });

  const selectedPortal = useMemo(
    () =>
      LOGIN_PORTAL_OPTIONS.find((item) => item.id === selectedPortalId) ??
      LOGIN_PORTAL_OPTIONS[0],
    [selectedPortalId]
  );

  const detectedIdentity = useMemo(
    () =>
      values.email.trim()
        ? resolveKprietEmail(values.email, "Department")
        : null,
    [values.email]
  );

  const registerHref = redirectParam
    ? `/register?redirect=${encodeURIComponent(redirectParam)}`
    : "/register";

  function handlePortalSelect(portalId: string) {
    setSelectedPortalId(portalId);
    const option = LOGIN_PORTAL_OPTIONS.find((item) => item.id === portalId);
    if (!option) return;

    if (portalId === "placement-director") {
      setField("email", "placement@kpriet.ac.in");
    } else if (portalId === "admin") {
      setField("email", "admin@kpriet.ac.in");
    }
  }

  return (
    <AuthCardShell
      title="Sign in to KPR-PIP"
      subtitle="Choose your institutional login type or enter your @kpriet.ac.in email."
      footer={
        <p>
          New to KPR-PIP?{" "}
          <Link
            href={registerHref}
            className="font-medium text-brand-deep-teal underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal rounded"
          >
            Create an account
          </Link>
        </p>
      }
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        <FormAlert message={errorMessage} />

        <div>
          <label
            htmlFor="login-portal-role"
            className="block text-sm font-medium text-brand-navy"
          >
            Login as
          </label>
          <div className="mt-1.5">
            <select
              id="login-portal-role"
              value={selectedPortalId}
              disabled={isSubmitting}
              onChange={(e) => handlePortalSelect(e.target.value)}
              className={getControlClassName(false)}
            >
              {LOGIN_PORTAL_OPTIONS.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.label} ({option.patternExample})
                </option>
              ))}
            </select>
          </div>
          <p className="mt-1 text-xs text-brand-slate">
            {selectedPortal.scopeNote}
          </p>
        </div>

        <div>
          <label
            htmlFor="login-email"
            className="block text-sm font-medium text-brand-navy"
          >
            Institutional email
          </label>
          <div className="mt-1.5">
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="email"
              required
              disabled={isSubmitting}
              placeholder={selectedPortal.patternExample}
              value={values.email}
              onChange={(e) => setField("email", e.target.value)}
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={
                fieldErrors.email ? "login-email-error" : "login-email-detected"
              }
              className={getControlClassName(Boolean(fieldErrors.email))}
            />
          </div>
          <FieldError id="login-email-error" message={fieldErrors.email} />

          {detectedIdentity && (
            <p
              id="login-email-detected"
              aria-live="polite"
              className="mt-1.5 text-xs text-brand-slate"
            >
              {detectedIdentity.valid ? (
                <>
                  Identified pattern:{" "}
                  <span className="font-medium text-brand-navy">
                    {detectedIdentity.label}
                  </span>{" "}
                  ({detectedIdentity.role})
                </>
              ) : (
                <span className="font-medium text-brand-maroon">{detectedIdentity.reason}</span>
              )}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="login-password"
            className="block text-sm font-medium text-brand-navy"
          >
            Password
          </label>
          <div className="mt-1.5">
            <PasswordInput
              id="login-password"
              name="password"
              value={values.password}
              autoComplete="current-password"
              placeholder="Enter your password"
              disabled={isSubmitting}
              hasError={Boolean(fieldErrors.password)}
              describedBy={
                fieldErrors.password ? "login-password-error" : undefined
              }
              onChange={(value) => setField("password", value)}
            />
          </div>
          <FieldError id="login-password-error" message={fieldErrors.password} />
        </div>

        <button
          type="submit"
          disabled={isSubmitting}
          aria-busy={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-md bg-brand-navy px-4 py-2.5 text-sm font-medium text-brand-white shadow-xs transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {isSubmitting ? (
            <>
              <SpinnerIcon />
              <span>Signing in...</span>
            </>
          ) : (
            <span>Sign in</span>
          )}
        </button>
      </form>
    </AuthCardShell>
  );
}
