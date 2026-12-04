import { Suspense } from "react";
import type { Metadata } from "next";
import { AptitudeHubClient } from "@/modules/aptitude/components/AptitudeHubClient";

export const metadata: Metadata = {
  title: "Aptitude Assessments",
  description:
    "View eligible aptitude tests, complete AI-proctored assessments, and review attempt history.",
};

export default function AptitudePage() {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-brand-mist px-6 py-12 text-sm text-brand-slate">
          Loading assessments...
        </div>
      }
    >
      <AptitudeHubClient />
    </Suspense>
  );
}
