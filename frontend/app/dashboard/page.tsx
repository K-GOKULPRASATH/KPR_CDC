import { Suspense } from "react";
import type { Metadata } from "next";
import { DashboardShell } from "@/modules/auth/components/DashboardShell";

export const metadata: Metadata = {
  title: "Dashboard | KPR-PIP",
  description: "Role-aware KPR-PIP placement and interview preparation workspace.",
};

function DashboardLoadingFallback() {
  return (
    <div className="min-h-screen bg-slate-50 px-6 py-12">
      <div
        role="status"
        aria-live="polite"
        className="mx-auto max-w-5xl rounded-lg border border-slate-200 bg-white p-6 text-sm text-slate-600 shadow-xs"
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
