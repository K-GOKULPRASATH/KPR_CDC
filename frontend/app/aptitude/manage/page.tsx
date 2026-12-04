import { Suspense } from "react";
import type { Metadata } from "next";
import { RoleGuard } from "@/modules/auth/components/RoleGuard";
import { StaffManageShell } from "@/modules/aptitude/components/StaffManageShell";

export const metadata: Metadata = {
  title: "Assessment Management",
  description:
    "Author aptitude question banks, configure cohort tests, and review proctoring reports.",
};

export default function AptitudeManagePage() {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-brand-mist px-6 py-12 text-sm text-brand-slate">
          Loading management console...
        </div>
      }
    >
      <RoleGuard allowedRoles={["STAFF", "ADMIN"]}>
        <StaffManageShell />
      </RoleGuard>
    </Suspense>
  );
}
