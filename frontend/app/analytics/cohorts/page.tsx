import { Suspense } from "react";
import type { Metadata } from "next";
import { CohortsConsoleClient } from "@/modules/analytics/components/CohortsConsoleClient";

export const metadata: Metadata = {
  title: "Cohort Governance",
  description:
    "Configure dynamic department cohorts, curated training batches, and readiness exports.",
};

export default function AnalyticsCohortsPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-brand-slate sm:px-6">
          Loading cohorts console...
        </main>
      }
    >
      <CohortsConsoleClient />
    </Suspense>
  );
}
