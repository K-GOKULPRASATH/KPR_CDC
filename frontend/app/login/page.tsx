import { Suspense } from "react";
import type { Metadata } from "next";
import { LoginForm } from "@/modules/auth/components/LoginForm";

export const metadata: Metadata = {
  title: "Sign In",
  description: "Sign in to your KPRIET placement and interview preparation workspace.",
};

function AuthLoadingFallback({ label }: { label: string }) {
  return (
    <div className="min-h-screen flex items-center justify-center bg-brand-mist px-4">
      <div
        role="status"
        aria-live="polite"
        className="w-full max-w-md rounded-xl border border-brand-navy-20 bg-brand-white p-8 text-center text-sm text-brand-slate shadow-xs"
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
