import { Suspense } from "react";
import type { Metadata } from "next";
import { CompilerHubClient } from "@/modules/compiler/components/CompilerHubClient";

export const metadata: Metadata = {
  title: "Coding Practice Compiler",
  description:
    "Solve cohort-assigned coding problems in Java, C++, Python, and JavaScript with automated test execution.",
};

export default function CompilerPage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-brand-slate sm:px-6">
          Loading coding catalog...
        </main>
      }
    >
      <CompilerHubClient />
    </Suspense>
  );
}
