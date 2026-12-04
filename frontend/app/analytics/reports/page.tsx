import { Suspense } from "react";
import { ReportsConsoleClient } from "@/modules/analytics/components/ReportsConsoleClient";

export default function AnalyticsReportsPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading reports console...
        </main>
      }
    >
      <ReportsConsoleClient />
    </Suspense>
  );
}
