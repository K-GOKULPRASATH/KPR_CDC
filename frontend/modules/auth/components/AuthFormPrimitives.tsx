"use client";

import { useState, type ReactNode } from "react";
import Link from "next/link";

export function getControlClassName(hasError: boolean): string {
  const base =
    "block w-full rounded-md border bg-white px-3 py-2 text-sm text-slate-900 placeholder:text-slate-400 shadow-xs transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-1 disabled:cursor-not-allowed disabled:bg-slate-100 disabled:text-slate-500";
  return hasError
    ? `${base} border-red-400 focus-visible:ring-red-500`
    : `${base} border-slate-300 focus-visible:border-slate-500 focus-visible:ring-slate-500`;
}

export function FormAlert({ message }: { message: string | null }) {
  if (!message) {
    return null;
  }

  return (
    <div
      role="alert"
      aria-live="assertive"
      className="rounded-md border border-red-200 bg-red-50 px-3.5 py-2.5 text-sm text-red-800"
    >
      {message}
    </div>
  );
}

export function FieldError({ id, message }: { id: string; message?: string }) {
  if (!message) {
    return null;
  }

  return (
    <p id={id} role="alert" className="mt-1.5 text-xs font-medium text-red-700">
      {message}
    </p>
  );
}

export function SpinnerIcon() {
  return (
    <svg
      aria-hidden="true"
      className="h-4 w-4 animate-spin text-current"
      viewBox="0 0 24 24"
      fill="none"
    >
      <circle
        className="opacity-25"
        cx="12"
        cy="12"
        r="10"
        stroke="currentColor"
        strokeWidth="4"
      />
      <path
        className="opacity-75"
        fill="currentColor"
        d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"
      />
    </svg>
  );
}

interface PasswordInputProps {
  id: string;
  name: string;
  value: string;
  autoComplete: "current-password" | "new-password";
  minLength?: number;
  maxLength?: number;
  placeholder?: string;
  disabled?: boolean;
  hasError: boolean;
  describedBy?: string;
  onChange: (value: string) => void;
}

export function PasswordInput({
  id,
  name,
  value,
  autoComplete,
  minLength,
  maxLength,
  placeholder,
  disabled,
  hasError,
  describedBy,
  onChange,
}: PasswordInputProps) {
  const [visible, setVisible] = useState(false);

  return (
    <div className="relative">
      <input
        id={id}
        name={name}
        type={visible ? "text" : "password"}
        autoComplete={autoComplete}
        minLength={minLength}
        maxLength={maxLength}
        placeholder={placeholder}
        required
        disabled={disabled}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        aria-invalid={hasError}
        aria-describedby={describedBy}
        className={`${getControlClassName(hasError)} pr-16`}
      />
      <button
        type="button"
        disabled={disabled}
        aria-pressed={visible}
        aria-label={visible ? "Hide password" : "Show password"}
        onClick={() => setVisible((prev) => !prev)}
        className="absolute inset-y-0 right-1.5 my-1 rounded px-2 text-xs font-medium text-slate-600 hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 disabled:opacity-50"
      >
        {visible ? "Hide" : "Show"}
      </button>
    </div>
  );
}

interface AuthCardShellProps {
  title: string;
  subtitle: string;
  children: ReactNode;
  footer: ReactNode;
}

export function AuthCardShell({
  title,
  subtitle,
  children,
  footer,
}: AuthCardShellProps) {
  return (
    <div className="min-h-screen flex flex-col justify-center bg-slate-50 px-4 py-12 sm:px-6">
      <div className="mx-auto w-full max-w-md space-y-6">
        <div className="text-center">
          <Link
            href="/"
            className="inline-block text-sm font-semibold tracking-tight text-slate-900 hover:text-slate-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 rounded px-1"
          >
            KPR-PIP
          </Link>
          <h1 className="mt-3 text-2xl font-semibold tracking-tight text-slate-900">
            {title}
          </h1>
          <p className="mt-1.5 text-sm text-slate-600">{subtitle}</p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-6 shadow-xs sm:p-8">
          {children}
        </div>

        <div className="text-center text-sm text-slate-600">{footer}</div>
      </div>
    </div>
  );
}
