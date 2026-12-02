"use client";

import { useCallback, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import {
  extractFormErrors,
  resolveSafePostAuthRedirect,
  validateEmailField,
} from "@/modules/auth/hooks/authFormUtils";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { RegisterRequest, Role } from "@/modules/auth/types/auth.types";

const REGISTER_FIELDS = [
  "name",
  "email",
  "password",
  "role",
  "department",
] as const;

const VALID_ROLES: readonly Role[] = ["STUDENT", "STAFF", "ADMIN"];

export type RegisterFieldErrors = Partial<Record<keyof RegisterRequest, string>>;

export interface UseRegisterFormOptions {
  redirectTo?: string | null;
  defaultRole?: Role;
}

export interface UseRegisterFormResult {
  values: RegisterRequest;
  fieldErrors: RegisterFieldErrors;
  errorMessage: string | null;
  isSubmitting: boolean;
  setField: <K extends keyof RegisterRequest>(
    field: K,
    value: RegisterRequest[K]
  ) => void;
  handleSubmit: (event?: FormEvent<HTMLFormElement>) => Promise<boolean>;
  resetErrors: () => void;
}

function validateRegisterValues(values: RegisterRequest): RegisterFieldErrors {
  const errors: RegisterFieldErrors = {};

  const trimmedName = values.name.trim();
  if (!trimmedName) {
    errors.name = "Name is required";
  } else if (trimmedName.length < 2 || trimmedName.length > 120) {
    errors.name = "Name must be between 2 and 120 characters";
  }

  const emailError = validateEmailField(values.email);
  if (emailError) {
    errors.email = emailError;
  }

  if (!values.password) {
    errors.password = "Password is required";
  } else if (values.password.length < 8 || values.password.length > 72) {
    errors.password = "Password must be between 8 and 72 characters";
  }

  if (!VALID_ROLES.includes(values.role)) {
    errors.role = "Role is required";
  }

  const trimmedDepartment = values.department.trim();
  if (!trimmedDepartment) {
    errors.department = "Department is required";
  } else if (trimmedDepartment.length < 2 || trimmedDepartment.length > 100) {
    errors.department = "Department must be between 2 and 100 characters";
  }

  return errors;
}

/**
 * Manages registration form state, client-side validation matching Spring Boot
 * constraints, ProblemDetail field/banner error mapping, and safe navigation.
 */
export function useRegisterForm(
  options: UseRegisterFormOptions = {}
): UseRegisterFormResult {
  const router = useRouter();
  const { register } = useAuth();

  const [values, setValues] = useState<RegisterRequest>({
    name: "",
    email: "",
    password: "",
    role: options.defaultRole ?? "STUDENT",
    department: "",
  });
  const [fieldErrors, setFieldErrors] = useState<RegisterFieldErrors>({});
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);

  const resetErrors = useCallback(() => {
    setFieldErrors({});
    setErrorMessage(null);
  }, []);

  const setField = useCallback(
    <K extends keyof RegisterRequest>(field: K, value: RegisterRequest[K]) => {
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

      const validationErrors = validateRegisterValues(values);
      if (Object.keys(validationErrors).length > 0) {
        setFieldErrors(validationErrors);
        setErrorMessage(null);
        return false;
      }

      setIsSubmitting(true);
      setFieldErrors({});
      setErrorMessage(null);

      try {
        await register({
          name: values.name.trim(),
          email: values.email.trim(),
          password: values.password,
          role: values.role,
          department: values.department.trim(),
        });
        const target = resolveSafePostAuthRedirect(options.redirectTo);
        router.replace(target);
        return true;
      } catch (error) {
        const mapped = extractFormErrors(
          error,
          REGISTER_FIELDS,
          "Unable to create account. Please try again."
        );
        setFieldErrors(mapped.fieldErrors);
        setErrorMessage(mapped.errorMessage);
        return false;
      } finally {
        setIsSubmitting(false);
      }
    },
    [isSubmitting, options.redirectTo, register, router, values]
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
