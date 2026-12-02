import { Suspense } from "react";
import { ResultPageClient } from "@/modules/aptitude/components/ResultPageClient";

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
        <div className="min-h-screen bg-slate-50 px-6 py-12 text-sm text-slate-600">
          Loading result...
        </div>
      }
    >
      <ResultLoader params={params} />
    </Suspense>
  );
}
