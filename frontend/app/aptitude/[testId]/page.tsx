import { Suspense } from "react";
import { ExamRunner } from "@/modules/aptitude/components/ExamRunner";

async function ExamRunnerLoader({
  params,
}: {
  params: Promise<{ testId: string }>;
}) {
  const { testId } = await params;
  return <ExamRunner testId={testId} />;
}

export default function AptitudeTestPage({
  params,
}: {
  params: Promise<{ testId: string }>;
}) {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-slate-50 px-6 py-12 text-sm text-slate-600">
          Loading exam session...
        </div>
      }
    >
      <ExamRunnerLoader params={params} />
    </Suspense>
  );
}
