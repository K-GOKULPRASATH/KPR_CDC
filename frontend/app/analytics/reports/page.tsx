import { Suspense } from "react";
import type { Metadata } from "next";
import { ReportsConsoleClient } from "@/modules/analytics/components/ReportsConsoleClient";

export const metadata: Metadata = {
  title: "Readiness Configs & Reports",
  description:
    "Manage institutional readiness weights, print executive reports, and inspect analytics audit logs.",
};

export default function AnalyticsReportsPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-brand-slate sm:px-6">
          Loading reports console...
        </main>
      }
    >
      <ReportsConsoleClient />
    </Suspense>
  );
}
