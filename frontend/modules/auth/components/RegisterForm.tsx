"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useRegisterForm } from "@/modules/auth/hooks/useRegisterForm";
import type { Role } from "@/modules/auth/types/auth.types";
import {
  AuthCardShell,
  FieldError,
  FormAlert,
  PasswordInput,
  SpinnerIcon,
  getControlClassName,
} from "@/modules/auth/components/AuthFormPrimitives";

const SELF_REGISTER_ROLES: ReadonlyArray<{ value: Role; label: string }> = [
  { value: "STUDENT", label: "Student" },
  { value: "STAFF", label: "Staff / Faculty" },
];

const DEPARTMENT_SUGGESTIONS = [
  "CSE",
  "ECE",
  "EEE",
  "IT",
  "MECH",
  "CIVIL",
  "AI & DS",
  "Placement",
] as const;

/**
 * Accessible, brand-neutral registration form wired to `useRegisterForm`.
 */
export function RegisterForm() {
  const searchParams = useSearchParams();
  const redirectParam = searchParams.get("redirect");

  const {
    values,
    fieldErrors,
    errorMessage,
    isSubmitting,
    setField,
    handleSubmit,
  } = useRegisterForm({
    redirectTo: redirectParam,
    defaultRole: "STUDENT",
  });

  const loginHref = redirectParam
    ? `/login?redirect=${encodeURIComponent(redirectParam)}`
    : "/login";

  const passwordDescribedBy = fieldErrors.password
    ? "register-password-hint register-password-error"
    : "register-password-hint";

  const roleDescribedBy = fieldErrors.role
    ? "register-role-hint register-role-error"
    : "register-role-hint";

  return (
    <AuthCardShell
      title="Create your account"
      subtitle="Register as a student or staff member to access KPR-PIP."
      footer={
        <p>
          Already have an account?{" "}
          <Link
            href={loginHref}
            className="font-medium text-slate-900 underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 rounded"
          >
            Sign in
          </Link>
        </p>
      }
    >
      <form onSubmit={handleSubmit} noValidate className="space-y-4">
        <FormAlert message={errorMessage} />

        <div>
          <label
            htmlFor="register-name"
            className="block text-sm font-medium text-slate-800"
          >
            Full name
          </label>
          <div className="mt-1.5">
            <input
              id="register-name"
              name="name"
              type="text"
              autoComplete="name"
              minLength={2}
              maxLength={120}
              required
              disabled={isSubmitting}
              placeholder="Aarav Kumar"
              value={values.name}
              onChange={(e) => setField("name", e.target.value)}
              aria-invalid={Boolean(fieldErrors.name)}
              aria-describedby={
                fieldErrors.name ? "register-name-error" : undefined
              }
              className={getControlClassName(Boolean(fieldErrors.name))}
            />
          </div>
          <FieldError id="register-name-error" message={fieldErrors.name} />
        </div>

        <div>
          <label
            htmlFor="register-email"
            className="block text-sm font-medium text-slate-800"
          >
            Email address
          </label>
          <div className="mt-1.5">
            <input
              id="register-email"
              name="email"
              type="email"
              autoComplete="email"
              maxLength={255}
              required
              disabled={isSubmitting}
              placeholder="you@kpriet.ac.in"
              value={values.email}
              onChange={(e) => setField("email", e.target.value)}
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={
                fieldErrors.email ? "register-email-error" : undefined
              }
              className={getControlClassName(Boolean(fieldErrors.email))}
            />
          </div>
          <FieldError id="register-email-error" message={fieldErrors.email} />
        </div>

        <div>
          <label
            htmlFor="register-password"
            className="block text-sm font-medium text-slate-800"
          >
            Password
          </label>
          <div className="mt-1.5">
            <PasswordInput
              id="register-password"
              name="password"
              value={values.password}
              autoComplete="new-password"
              minLength={8}
              maxLength={72}
              placeholder="Minimum 8 characters"
              disabled={isSubmitting}
              hasError={Boolean(fieldErrors.password)}
              describedBy={passwordDescribedBy}
              onChange={(value) => setField("password", value)}
            />
          </div>
          <p id="register-password-hint" className="mt-1 text-xs text-slate-500">
            Use 8 to 72 characters.
          </p>
          <FieldError
            id="register-password-error"
            message={fieldErrors.password}
          />
        </div>

        <div className="grid gap-4 sm:grid-cols-2">
          <div>
            <label
              htmlFor="register-role"
              className="block text-sm font-medium text-slate-800"
            >
              Role
            </label>
            <div className="mt-1.5">
              <select
                id="register-role"
                name="role"
                required
                disabled={isSubmitting}
                value={values.role}
                onChange={(e) => setField("role", e.target.value as Role)}
                aria-invalid={Boolean(fieldErrors.role)}
                aria-describedby={roleDescribedBy}
                className={getControlClassName(Boolean(fieldErrors.role))}
              >
                {SELF_REGISTER_ROLES.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </div>
            <FieldError id="register-role-error" message={fieldErrors.role} />
          </div>

          <div>
            <label
              htmlFor="register-department"
              className="block text-sm font-medium text-slate-800"
            >
              Department
            </label>
            <div className="mt-1.5">
              <input
                id="register-department"
                name="department"
                type="text"
                list="register-department-options"
                minLength={2}
                maxLength={100}
                required
                disabled={isSubmitting}
                placeholder="e.g., CSE"
                value={values.department}
                onChange={(e) => setField("department", e.target.value)}
                aria-invalid={Boolean(fieldErrors.department)}
                aria-describedby={
                  fieldErrors.department ? "register-department-error" : undefined
                }
                className={getControlClassName(Boolean(fieldErrors.department))}
              />
              <datalist id="register-department-options">
                {DEPARTMENT_SUGGESTIONS.map((dept) => (
                  <option key={dept} value={dept} />
                ))}
              </datalist>
            </div>
            <FieldError
              id="register-department-error"
              message={fieldErrors.department}
            />
          </div>
        </div>

        <p id="register-role-hint" className="text-xs text-slate-500">
          Note: <span className="font-medium text-slate-700">ADMIN</span>{" "}
          accounts are provisioned internally and cannot be self-registered.
        </p>

        <button
          type="submit"
          disabled={isSubmitting}
          aria-busy={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-md bg-slate-900 px-4 py-2.5 text-sm font-medium text-white shadow-xs transition-colors hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {isSubmitting ? (
            <>
              <SpinnerIcon />
              <span>Creating account...</span>
            </>
          ) : (
            <span>Create account</span>
          )}
        </button>
      </form>
    </AuthCardShell>
  );
}
