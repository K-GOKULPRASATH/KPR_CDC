import { Suspense } from "react";
import { AptitudeHubClient } from "@/modules/aptitude/components/AptitudeHubClient";

export default function AptitudePage() {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-slate-50 px-6 py-12 text-sm text-slate-600">
          Loading assessments...
        </div>
      }
    >
      <AptitudeHubClient />
    </Suspense>
  );
}
