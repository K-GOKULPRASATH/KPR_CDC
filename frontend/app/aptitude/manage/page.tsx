import { Suspense } from "react";
import { RoleGuard } from "@/modules/auth/components/RoleGuard";
import { StaffManageShell } from "@/modules/aptitude/components/StaffManageShell";

export default function AptitudeManagePage() {
  return (
    <Suspense
      fallback={
        <div className="min-h-screen bg-slate-50 px-6 py-12 text-sm text-slate-600">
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
