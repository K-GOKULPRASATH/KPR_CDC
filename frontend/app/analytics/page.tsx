import { Suspense } from "react";
import { AnalyticsHubClient } from "@/modules/analytics/components/AnalyticsHubClient";

export default function AnalyticsPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading placement readiness analytics...
        </main>
      }
    >
      <AnalyticsHubClient />
    </Suspense>
  );
}
