"use client";

import { useCallback, useMemo, useState, type FormEvent } from "react";
import { useRouter } from "next/navigation";
import {
  extractFormErrors,
  resolveSafePostAuthRedirect,
} from "@/modules/auth/hooks/authFormUtils";
import { useAuth } from "@/modules/auth/hooks/useAuth";
import type { Designation, RegisterRequest } from "@/modules/auth/types/auth.types";
import {
  PLACEMENT_DEPARTMENT,
  resolveKprietEmail,
  type ResolvedKprietEmail,
} from "@/modules/auth/utils/kprietEmailPolicy";

const REGISTER_FIELDS = [
  "name",
  "email",
  "password",
  "department",
  "designation",
] as const;

export type RegisterFormValues = {
  name: string;
  email: string;
  password: string;
  department: string;
  designation: Designation | "";
};

export type RegisterFieldErrors = Partial<
  Record<keyof RegisterFormValues, string>
>;

export interface UseRegisterFormOptions {
  redirectTo?: string | null;
}

export interface UseRegisterFormResult {
  values: RegisterFormValues;
  resolvedEmail: ResolvedKprietEmail;
  fieldErrors: RegisterFieldErrors;
  errorMessage: string | null;
  isSubmitting: boolean;
  setField: <K extends keyof RegisterFormValues>(
    field: K,
    value: RegisterFormValues[K]
  ) => void;
  handleSubmit: (event?: FormEvent<HTMLFormElement>) => Promise<boolean>;
  resetErrors: () => void;
}

function validateRegisterValues(
  values: RegisterFormValues,
  resolved: ResolvedKprietEmail
): RegisterFieldErrors {
  const errors: RegisterFieldErrors = {};

  const trimmedName = values.name.trim();
  if (!trimmedName) {
    errors.name = "Name is required";
  } else if (trimmedName.length < 2 || trimmedName.length > 120) {
    errors.name = "Name must be between 2 and 120 characters";
  }

  if (!resolved.valid) {
    errors.email = resolved.reason;
  }

  if (!values.password) {
    errors.password = "Password is required";
  } else if (values.password.length < 8 || values.password.length > 72) {
    errors.password = "Password must be between 8 and 72 characters";
  }

  if (resolved.valid && resolved.departmentEditable) {
    const trimmedDept = values.department.trim();
    if (!trimmedDept) {
      errors.department = "Department is required";
    } else if (trimmedDept.length < 2 || trimmedDept.length > 100) {
      errors.department = "Department must be between 2 and 100 characters";
    }
  }

  if (
    resolved.valid &&
    resolved.requiresPlacementSubRole &&
    values.designation !== "PLACEMENT_OFFICER" &&
    values.designation !== "TECHNICAL_TRAINER"
  ) {
    errors.designation =
      "Select Placement Officer or Technical Trainer for the Placement department.";
  }

  return errors;
}

/**
 * Manages registration form state with live KPRIET email-pattern role & designation
 * detection, department/Placement sub-role validation, and RFC 7807 error mapping.
 */
export function useRegisterForm(
  options: UseRegisterFormOptions = {}
): UseRegisterFormResult {
  const router = useRouter();
  const { register } = useAuth();

  const [values, setValues] = useState<RegisterFormValues>({
    name: "",
    email: "",
    password: "",
    department: "",
    designation: "",
  });
  const [fieldErrors, setFieldErrors] = useState<RegisterFieldErrors>({});
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);

  const resolvedEmail = useMemo(
    () =>
      resolveKprietEmail(
        values.email,
        values.department,
        values.designation || undefined
      ),
    [values.department, values.designation, values.email]
  );

  const resetErrors = useCallback(() => {
    setFieldErrors({});
    setErrorMessage(null);
  }, []);

  const setField = useCallback(
    <K extends keyof RegisterFormValues>(
      field: K,
      value: RegisterFormValues[K]
    ) => {
      setValues((prev) => {
        const next = { ...prev, [field]: value };
        if (
          field === "department" &&
          String(value).trim().toLowerCase() !==
            PLACEMENT_DEPARTMENT.toLowerCase()
        ) {
          next.designation = "";
        }
        return next;
      });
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

      const validationErrors = validateRegisterValues(values, resolvedEmail);
      if (Object.keys(validationErrors).length > 0) {
        setFieldErrors(validationErrors);
        setErrorMessage(null);
        return false;
      }

      setIsSubmitting(true);
      setFieldErrors({});
      setErrorMessage(null);

      try {
        const effectiveDepartment =
          resolvedEmail.valid && !resolvedEmail.departmentEditable
            ? resolvedEmail.inferredDepartment
            : values.department.trim() ||
              (resolvedEmail.valid ? resolvedEmail.inferredDepartment : undefined);

        const payload: RegisterRequest = {
          name: values.name.trim(),
          email: values.email.trim(),
          password: values.password,
          ...(effectiveDepartment ? { department: effectiveDepartment } : {}),
          ...(resolvedEmail.valid && resolvedEmail.requiresPlacementSubRole
            ? {
                designation: values.designation as
                  | "PLACEMENT_OFFICER"
                  | "TECHNICAL_TRAINER",
              }
            : {}),
        };

        await register(payload);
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
    [isSubmitting, options.redirectTo, register, resolvedEmail, router, values]
  );

  return {
    values,
    resolvedEmail,
    fieldErrors,
    errorMessage,
    isSubmitting,
    setField,
    handleSubmit,
    resetErrors,
  };
}
