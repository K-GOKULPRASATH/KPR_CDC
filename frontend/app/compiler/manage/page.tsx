import { Suspense } from "react";
import type { Metadata } from "next";
import { CompilerManageShell } from "@/modules/compiler/components/CompilerManageShell";

export const metadata: Metadata = {
  title: "Coding Problem Management",
  description:
    "Author coding challenges, manage sample and hidden test cases, and inspect student submissions.",
};

export default function CompilerManagePage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-brand-slate sm:px-6">
          Loading coding authoring console...
        </main>
      }
    >
      <CompilerManageShell />
    </Suspense>
  );
}
