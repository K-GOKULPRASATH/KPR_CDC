import { Suspense } from "react";
import type { Metadata } from "next";
import { ExamRunner } from "@/modules/aptitude/components/ExamRunner";

export const metadata: Metadata = {
  title: "Assessment Session",
  description: "Active KPRIET timed aptitude assessment session.",
};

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
        <div className="min-h-screen bg-brand-mist px-6 py-12 text-sm text-brand-slate">
          Loading exam session...
        </div>
      }
    >
      <ExamRunnerLoader params={params} />
    </Suspense>
  );
}
