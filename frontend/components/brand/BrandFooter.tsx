import React from "react";

export interface BrandFooterProps {
  maxWidthClass?: string;
}

export function BrandFooter({ maxWidthClass = "max-w-6xl" }: BrandFooterProps) {
  return (
    <footer className="bg-brand-navy text-brand-white border-t border-brand-navy-80 print:hidden">
      <div
        className={`mx-auto flex ${maxWidthClass} flex-col gap-2 px-6 py-5 text-xs sm:flex-row sm:items-center sm:justify-between`}
      >
        <span className="font-medium text-brand-white">
          KPR Institute of Engineering and Technology — Coimbatore
        </span>
        <span className="text-brand-foil-silver">
          Placement &amp; Interview Preparation Platform
        </span>
      </div>
    </footer>
  );
}
