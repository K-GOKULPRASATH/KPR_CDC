import { Suspense } from "react";
import type { Metadata } from "next";
import { DashboardShell } from "@/modules/auth/components/DashboardShell";

export const metadata: Metadata = {
  title: "Dashboard",
  description: "Role-aware KPRIET placement and interview preparation workspace.",
};

function DashboardLoadingFallback() {
  return (
    <div className="min-h-screen bg-brand-mist px-6 py-12">
      <div
        role="status"
        aria-live="polite"
        className="mx-auto max-w-5xl rounded-lg border border-brand-navy-20 bg-brand-white p-6 text-sm text-brand-slate shadow-xs"
      >
        Loading dashboard workspace...
      </div>
    </div>
  );
}

export default function DashboardPage() {
  return (
    <Suspense fallback={<DashboardLoadingFallback />}>
      <DashboardShell />
    </Suspense>
  );
}
