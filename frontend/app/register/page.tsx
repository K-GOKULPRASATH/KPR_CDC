import { Suspense } from "react";
import type { Metadata } from "next";
import { RegisterForm } from "@/modules/auth/components/RegisterForm";

export const metadata: Metadata = {
  title: "Create Account",
  description: "Register a student or staff account on the KPRIET KPR-PIP platform.",
};

function RegisterLoadingFallback() {
  return (
    <div className="min-h-screen flex items-center justify-center bg-brand-mist px-4">
      <div
        role="status"
        aria-live="polite"
        className="w-full max-w-md rounded-xl border border-brand-navy-20 bg-brand-white p-8 text-center text-sm text-brand-slate shadow-xs"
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
