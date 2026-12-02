"use client";

import { useCallback, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import {
  extractFormErrors,
  resolveSafePostAuthRedirect,
  validateEmailField,
} from "@/modules/auth/hooks/authFormUtils";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { LoginRequest } from "@/modules/auth/types/auth.types";

const LOGIN_FIELDS = ["email", "password"] as const;

export type LoginFieldErrors = Partial<Record<keyof LoginRequest, string>>;

export interface UseLoginFormOptions {
  redirectTo?: string | null;
}

export interface UseLoginFormResult {
  values: LoginRequest;
  fieldErrors: LoginFieldErrors;
  errorMessage: string | null;
  isSubmitting: boolean;
  setField: <K extends keyof LoginRequest>(
    field: K,
    value: LoginRequest[K]
  ) => void;
  handleSubmit: (event?: FormEvent<HTMLFormElement>) => Promise<boolean>;
  resetErrors: () => void;
}

function validateLoginValues(values: LoginRequest): LoginFieldErrors {
  const errors: LoginFieldErrors = {};

  const emailError = validateEmailField(values.email);
  if (emailError) {
    errors.email = emailError;
  }

  if (!values.password) {
    errors.password = "Password is required";
  }

  return errors;
}

/**
 * Manages login form state, client-side validation, server ProblemDetail error
 * mapping, and safe post-login navigation.
 */
export function useLoginForm(
  options: UseLoginFormOptions = {}
): UseLoginFormResult {
  const router = useRouter();
  const { login } = useAuth();

  const [values, setValues] = useState<LoginRequest>({
    email: "",
    password: "",
  });
  const [fieldErrors, setFieldErrors] = useState<LoginFieldErrors>({});
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);

  const resetErrors = useCallback(() => {
    setFieldErrors({});
    setErrorMessage(null);
  }, []);

  const setField = useCallback(
    <K extends keyof LoginRequest>(field: K, value: LoginRequest[K]) => {
      setValues((prev) => ({ ...prev, [field]: value }));
      setFieldErrors((prev) => {
        if (!prev[field]) {
          return prev;
        }
        const next = { ...prev };
        delete next[field];
        return next;
      });
      setErrorMessage(null);
    },
    []
  );

  const handleSubmit = useCallback(
    async (event?: FormEvent<HTMLFormElement>): Promise<boolean> => {
      event?.preventDefault();
      if (isSubmitting) {
        return false;
      }

      const validationErrors = validateLoginValues(values);
      if (Object.keys(validationErrors).length > 0) {
        setFieldErrors(validationErrors);
        setErrorMessage(null);
        return false;
      }

      setIsSubmitting(true);
      setFieldErrors({});
      setErrorMessage(null);

      try {
        await login({
          email: values.email.trim(),
          password: values.password,
        });
        const target = resolveSafePostAuthRedirect(options.redirectTo);
        router.replace(target);
        return true;
      } catch (error) {
        const mapped = extractFormErrors(
          error,
          LOGIN_FIELDS,
          "Unable to sign in. Please try again."
        );
        setFieldErrors(mapped.fieldErrors);
        setErrorMessage(mapped.errorMessage);
        return false;
      } finally {
        setIsSubmitting(false);
      }
    },
    [isSubmitting, login, options.redirectTo, router, values]
  );

  return {
    values,
    fieldErrors,
    errorMessage,
    isSubmitting,
    setField,
    handleSubmit,
    resetErrors,
  };
}
