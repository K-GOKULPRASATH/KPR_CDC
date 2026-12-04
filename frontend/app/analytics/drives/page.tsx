import { Suspense } from "react";
import type { Metadata } from "next";
import { DrivesConsoleClient } from "@/modules/analytics/components/DrivesConsoleClient";

export const metadata: Metadata = {
  title: "Placement Drives",
  description:
    "Manage campus placement drive criteria, generate candidate shortlists, and track hiring stages.",
};

export default function AnalyticsDrivesPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-brand-slate sm:px-6">
          Loading placement drives console...
        </main>
      }
    >
      <DrivesConsoleClient />
    </Suspense>
  );
}
