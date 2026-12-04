"use client";

import { useState, type ReactNode } from "react";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";

export function getControlClassName(hasError: boolean): string {
  const base =
    "block w-full rounded-md border bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate shadow-xs transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-1 disabled:cursor-not-allowed disabled:bg-brand-mist disabled:text-brand-slate";
  return hasError
    ? `${base} border-brand-maroon focus-visible:ring-brand-maroon`
    : `${base} border-brand-navy-20 focus-visible:border-brand-deep-teal focus-visible:ring-brand-deep-teal`;
}

export function FormAlert({ message }: { message: string | null }) {
  if (!message) {
    return null;
  }

  return (
    <div
      role="alert"
      aria-live="assertive"
      className="rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-3.5 py-2.5 text-sm font-medium text-brand-navy"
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
    <p id={id} role="alert" className="mt-1.5 text-xs font-medium text-brand-maroon">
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
        className="absolute inset-y-0 right-1.5 my-1 rounded px-2 text-xs font-medium text-brand-slate hover:bg-brand-mist hover:text-brand-navy focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal disabled:opacity-50"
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
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Institutional Access" maxWidthClass="max-w-5xl" />

      <main className="flex flex-1 flex-col justify-center px-4 py-10 sm:px-6">
        <div className="mx-auto w-full max-w-md space-y-6">
          <div className="text-center">
            <p className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-deep-teal">
              KPRIET Coimbatore
            </p>
            <h1 className="mt-2 font-display text-2xl font-bold tracking-[-0.02em] text-brand-navy">
              {title}
            </h1>
            <p className="mt-1.5 text-sm leading-relaxed text-brand-slate">{subtitle}</p>
          </div>

          <div className="rounded-xl border border-brand-navy-20 border-t-4 border-t-brand-navy bg-brand-white p-6 shadow-xs sm:p-8">
            {children}
          </div>

          <div className="text-center text-sm text-brand-slate">{footer}</div>
        </div>
      </main>

      <BrandFooter maxWidthClass="max-w-5xl" />
    </div>
  );
}
