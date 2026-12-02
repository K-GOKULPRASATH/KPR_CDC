"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useLoginForm } from "@/modules/auth/hooks/useLoginForm";
import {
  AuthCardShell,
  FieldError,
  FormAlert,
  PasswordInput,
  SpinnerIcon,
  getControlClassName,
} from "@/modules/auth/components/AuthFormPrimitives";

/**
 * Accessible, brand-neutral sign-in form wired to `useLoginForm`.
 */
export function LoginForm() {
  const searchParams = useSearchParams();
  const redirectParam = searchParams.get("redirect");

  const {
    values,
    fieldErrors,
    errorMessage,
    isSubmitting,
    setField,
    handleSubmit,
  } = useLoginForm({ redirectTo: redirectParam });

  const registerHref = redirectParam
    ? `/register?redirect=${encodeURIComponent(redirectParam)}`
    : "/register";

  return (
    <AuthCardShell
      title="Sign in to KPR-PIP"
      subtitle="Enter your institutional credentials to continue."
      footer={
        <p>
          New to KPR-PIP?{" "}
          <Link
            href={registerHref}
            className="font-medium text-slate-900 underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 rounded"
          >
            Create an account
          </Link>
        </p>
      }
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-5">
        <FormAlert message={errorMessage} />

        <div>
          <label
            htmlFor="login-email"
            className="block text-sm font-medium text-slate-800"
          >
            Email address
          </label>
          <div className="mt-1.5">
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="email"
              required
              disabled={isSubmitting}
              placeholder="you@kpriet.ac.in"
              value={values.email}
              onChange={(e) => setField("email", e.target.value)}
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={fieldErrors.email ? "login-email-error" : undefined}
              className={getControlClassName(Boolean(fieldErrors.email))}
            />
          </div>
          <FieldError id="login-email-error" message={fieldErrors.email} />
        </div>

        <div>
          <label
            htmlFor="login-password"
            className="block text-sm font-medium text-slate-800"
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
          className="inline-flex w-full items-center justify-center gap-2 rounded-md bg-slate-900 px-4 py-2.5 text-sm font-medium text-white shadow-xs transition-colors hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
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
