import { Suspense } from "react";
import { CompilerManageShell } from "@/modules/compiler/components/CompilerManageShell";

export default function CompilerManagePage() {
  return (
    <Suspense
      fallback={
        <main className="mx-auto max-w-6xl px-4 py-8 text-sm text-slate-600 sm:px-6">
          Loading coding authoring console...
        </main>
      }
    >
      <CompilerManageShell />
    </Suspense>
  );
}
