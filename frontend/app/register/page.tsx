import { Suspense } from "react";
import type { Metadata } from "next";
import { RegisterForm } from "@/modules/auth/components/RegisterForm";

export const metadata: Metadata = {
  title: "Create Account | KPR-PIP",
  description: "Register a student or staff account on the KPR-PIP platform.",
};

function RegisterLoadingFallback() {
  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 px-4">
      <div
        role="status"
        aria-live="polite"
        className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-600 shadow-xs"
      >
        Loading registration form...
      </div>
    </div>
  );
}

export default function RegisterPage() {
  return (
    <Suspense fallback={<RegisterLoadingFallback />}>
      <RegisterForm />
    </Suspense>
  );
}
