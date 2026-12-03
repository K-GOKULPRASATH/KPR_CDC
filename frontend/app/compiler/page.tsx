import { Suspense } from "react";
import { CompilerHubClient } from "@/modules/compiler/components/CompilerHubClient";

export default function CompilerPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading coding catalog...
        </main>
      }
    >
      <CompilerHubClient />
    </Suspense>
  );
}
