"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useRegisterForm } from "@/modules/auth/hooks/useRegisterForm";
import type { Designation } from "@/modules/auth/types/auth.types";
import { PLACEMENT_SUBROLES } from "@/modules/auth/utils/kprietEmailPolicy";
import {
  AuthCardShell,
  FieldError,
  FormAlert,
  PasswordInput,
  SpinnerIcon,
  getControlClassName,
} from "@/modules/auth/components/AuthFormPrimitives";

const DEPARTMENT_SUGGESTIONS = [
  "CSE",
  "CSBS",
  "ECE",
  "EEE",
  "IT",
  "MECH",
  "CIVIL",
  "AI & DS",
  "AI & ML",
  "Placement",
] as const;

/**
 * Accessible, brand-neutral registration form that automatically resolves role
 * and designation from `@kpriet.ac.in` email patterns, with Placement sub-role
 * selection (`Placement Officer` / `Technical Trainer`) for Placement staff.
 */
export function RegisterForm() {
  const searchParams = useSearchParams();
  const redirectParam = searchParams.get("redirect");

  const {
    values,
    resolvedEmail,
    fieldErrors,
    errorMessage,
    isSubmitting,
    setField,
    handleSubmit,
  } = useRegisterForm({
    redirectTo: redirectParam,
  });

  const loginHref = redirectParam
    ? `/login?redirect=${encodeURIComponent(redirectParam)}`
    : "/login";

  const passwordDescribedBy = fieldErrors.password
    ? "register-password-hint register-password-error"
    : "register-password-hint";

  const showEditableDepartment =
    resolvedEmail.valid && resolvedEmail.departmentEditable;
  const showLockedDepartment =
    resolvedEmail.valid && !resolvedEmail.departmentEditable;
  const showPlacementDropdown =
    resolvedEmail.valid && resolvedEmail.requiresPlacementSubRole;

  return (
    <AuthCardShell
      title="Create your account"
      subtitle="Role and access scope are assigned automatically from your @kpriet.ac.in email."
      footer={
        <p>
          Already have an account?{" "}
          <Link
            href={loginHref}
            className="font-medium text-brand-deep-teal underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal rounded"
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
            className="block text-sm font-medium text-brand-navy"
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
            className="block text-sm font-medium text-brand-navy"
          >
            Institutional email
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
              placeholder="23cb001@kpriet.ac.in or gokulprasath.k@kpriet.ac.in"
              value={values.email}
              onChange={(e) => setField("email", e.target.value)}
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={
                fieldErrors.email
                  ? "register-email-pattern-guide register-email-error"
                  : "register-email-pattern-guide"
              }
              className={getControlClassName(Boolean(fieldErrors.email))}
            />
          </div>
          <FieldError id="register-email-error" message={fieldErrors.email} />

          <div
            id="register-email-pattern-guide"
            aria-live="polite"
            className="mt-2 rounded-md border border-brand-navy-20 bg-brand-mist px-3 py-2 text-xs text-brand-slate"
          >
            {!values.email.trim() ? (
              <div className="space-y-1">
                <p className="font-medium text-brand-navy">
                  Accepted KPRIET email patterns:
                </p>
                <ul className="list-disc space-y-0.5 pl-4">
                  <li>
                    <span className="font-mono text-brand-navy">23cb001@kpriet.ac.in</span> — Regular Student (Dept + Passing Year)
                  </li>
                  <li>
                    <span className="font-mono text-brand-navy">24cbl03@kpriet.ac.in</span> — Lateral Student (Dept + Passing Year)
                  </li>
                  <li>
                    <span className="font-mono text-brand-navy">gokulprasath.k@kpriet.ac.in</span> — Staff / Placement
                  </li>
                  <li>
                    <span className="font-mono text-brand-navy">aids@kpriet.ac.in</span> — Dept Office (e.g., cse / aids / placement)
                  </li>
                </ul>
              </div>
            ) : resolvedEmail.valid ? (
              <div className="space-y-0.5">
                <p className="font-medium text-brand-navy">
                  Detected: {resolvedEmail.label}{" "}
                  <span className="ml-1 inline-flex items-center rounded bg-brand-deep-teal-15 px-1.5 py-0.5 text-[11px] font-semibold text-brand-navy">
                    {resolvedEmail.role}
                  </span>
                </p>
                <p className="text-brand-slate">{resolvedEmail.scopeSummary}</p>
              </div>
            ) : (
              <p className="font-medium text-brand-maroon">{resolvedEmail.reason}</p>
            )}
          </div>
        </div>

        {showLockedDepartment && (
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <span className="block text-sm font-medium text-brand-navy">
                Assigned department
              </span>
              <div className="mt-1.5 rounded-md border border-brand-navy-20 bg-brand-mist px-3 py-2 text-sm font-medium text-brand-navy">
                {resolvedEmail.inferredDepartment}
              </div>
            </div>
            {resolvedEmail.inferredPassingYear !== null && (
              <div>
                <span className="block text-sm font-medium text-brand-navy">
                  Passing year cohort
                </span>
                <div className="mt-1.5 rounded-md border border-brand-navy-20 bg-brand-mist px-3 py-2 text-sm font-medium text-brand-navy">
                  {resolvedEmail.inferredPassingYear}
                </div>
              </div>
            )}
          </div>
        )}

        {showEditableDepartment && (
          <div>
            <label
              htmlFor="register-department"
              className="block text-sm font-medium text-brand-navy"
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
                placeholder="Select department (or Placement)"
                value={values.department}
                onChange={(e) => setField("department", e.target.value)}
                aria-invalid={Boolean(fieldErrors.department)}
                aria-describedby={
                  fieldErrors.department
                    ? "register-department-error"
                    : undefined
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
        )}

        {showPlacementDropdown && (
          <div>
            <label
              htmlFor="register-placement-designation"
              className="block text-sm font-medium text-brand-navy"
            >
              Placement role
            </label>
            <div className="mt-1.5">
              <select
                id="register-placement-designation"
                name="designation"
                required
                disabled={isSubmitting}
                value={values.designation}
                onChange={(e) =>
                  setField("designation", e.target.value as Designation | "")
                }
                aria-invalid={Boolean(fieldErrors.designation)}
                aria-describedby={
                  fieldErrors.designation
                    ? "register-designation-error"
                    : undefined
                }
                className={getControlClassName(Boolean(fieldErrors.designation))}
              >
                <option value="">Select Placement Officer or Technical Trainer</option>
                {PLACEMENT_SUBROLES.map((option) => (
                  <option key={option.value} value={option.value}>
                    {option.label}
                  </option>
                ))}
              </select>
            </div>
            <FieldError
              id="register-designation-error"
              message={fieldErrors.designation}
            />
          </div>
        )}

        <div>
          <label
            htmlFor="register-password"
            className="block text-sm font-medium text-brand-navy"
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
          <p id="register-password-hint" className="mt-1 text-xs text-brand-slate">
            Use 8 to 72 characters.
          </p>
          <FieldError
            id="register-password-error"
            message={fieldErrors.password}
          />
        </div>

        <p className="text-xs text-brand-slate">
          Note: <span className="font-medium text-brand-navy">admin@kpriet.ac.in</span>{" "}
          is provisioned internally to grant and revoke institutional access.
        </p>

        <button
          type="submit"
          disabled={isSubmitting}
          aria-busy={isSubmitting}
          className="inline-flex w-full items-center justify-center gap-2 rounded-md bg-brand-navy px-4 py-2.5 text-sm font-medium text-brand-white shadow-xs transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-60"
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
