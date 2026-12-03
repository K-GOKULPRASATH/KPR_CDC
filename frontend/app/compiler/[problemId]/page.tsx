import { Suspense } from "react";
import { CompilerWorkspaceClient } from "@/modules/compiler/components/CompilerWorkspaceClient";

interface CompilerProblemPageProps {
  params: Promise<{ problemId: string }>;
}

async function CompilerProblemLoader({
  params,
}: {
  params: Promise<{ problemId: string }>;
}) {
  const { problemId } = await params;
  return <CompilerWorkspaceClient problemId={problemId} />;
}

export default function CompilerProblemPage({
  params,
}: CompilerProblemPageProps) {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-7xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading problem IDE...
        </main>
      }
    >
      <CompilerProblemLoader params={params} />
    </Suspense>
  );
}
