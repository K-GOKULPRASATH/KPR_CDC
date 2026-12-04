import { Suspense } from "react";
import { DrivesConsoleClient } from "@/modules/analytics/components/DrivesConsoleClient";

export default function AnalyticsDrivesPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading placement drives console...
        </main>
      }
    >
      <DrivesConsoleClient />
    </Suspense>
  );
}
