import { Suspense } from "react";
import type { Metadata } from "next";
import { ResultPageClient } from "@/modules/aptitude/components/ResultPageClient";

export const metadata: Metadata = {
  title: "Assessment Result",
  description: "Aptitude test score breakdown and completion status.",
};

async function ResultLoader({
  params,
}: {
  params: Promise<{ testId: string }>;
}) {
  const { testId } = await params;
  return <ResultPageClient testId={testId} />;
}

export default function AptitudeResultPage({
  params,
}: {
  params: Promise<{ testId: string }>;
}) {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-brand-mist px-6 py-12 text-sm text-brand-slate">
          Loading result...
        </div>
      }
    >
      <ResultLoader params={params} />
    </Suspense>
  );
}
