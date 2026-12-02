import { Suspense } from "react";
import type { Metadata } from "next";
import { LoginForm } from "@/modules/auth/components/LoginForm";

export const metadata: Metadata = {
  title: "Sign In | KPR-PIP",
  description: "Sign in to your KPR-PIP placement and interview preparation workspace.",
};

function AuthLoadingFallback({ label }: { label: string }) {
  return (
    <div className="min-h-screen flex items-center justify-center bg-slate-50 px-4">
      <div
        role="status"
        aria-live="polite"
        className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-600 shadow-xs"
      >
        {label}
      </div>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<AuthLoadingFallback label="Loading sign-in form..." />}>
      <LoginForm />
    </Suspense>
  );
}
