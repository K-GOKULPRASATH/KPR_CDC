import { Suspense } from "react";
import { CohortsConsoleClient } from "@/modules/analytics/components/CohortsConsoleClient";

export default function AnalyticsCohortsPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading cohorts console...
        </main>
      }
    >
      <CohortsConsoleClient />
    </Suspense>
  );
}
