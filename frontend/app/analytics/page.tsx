import { Suspense } from "react";
import type { Metadata } from "next";
import { AnalyticsHubClient } from "@/modules/analytics/components/AnalyticsHubClient";

export const metadata: Metadata = {
  title: "Placement Readiness & Analytics",
  description:
    "Track placement readiness scores, cohort benchmarks, and drive eligibility across KPRIET.",
};

export default function AnalyticsPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-brand-slate sm:px-6">
          Loading placement readiness analytics...
        </main>
      }
    >
      <AnalyticsHubClient />
    </Suspense>
  );
}
