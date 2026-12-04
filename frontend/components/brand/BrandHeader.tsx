import React from "react";
import Link from "next/link";
import { KprietLogo } from "./KprietLogo";

export interface BrandHeaderProps {
  homeHref?: string;
  subtitle?: string;
  children?: React.ReactNode;
  maxWidthClass?: string;
}

export function BrandHeader({
  homeHref = "/",
  subtitle,
  children,
  maxWidthClass = "max-w-6xl",
}: BrandHeaderProps) {
  return (
    <header className="bg-brand-navy text-brand-white border-b-2 border-brand-foil-gold print:hidden">
      <div
        className={`mx-auto flex ${maxWidthClass} flex-wrap items-center justify-between gap-4 px-6 py-3`}
      >
        <div className="flex items-center gap-4">
          <Link
            href={homeHref}
            className="rounded-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold focus-visible:ring-offset-2 focus-visible:ring-offset-brand-navy"
          >
            <KprietLogo variant="white" />
          </Link>
          {subtitle ? (
            <div className="hidden border-l border-brand-navy-60 pl-4 sm:block">
              <p className="text-[11px] font-medium uppercase tracking-[0.15em] text-brand-foil-gold">
                KPR-PIP
              </p>
              <p className="text-xs text-brand-foil-silver">{subtitle}</p>
            </div>
          ) : null}
        </div>
        {children ? <div className="flex items-center gap-3">{children}</div> : null}
      </div>
    </header>
  );
}
