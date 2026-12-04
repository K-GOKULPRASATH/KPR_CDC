import React from "react";
import { KprietSymbol } from "./KprietSymbol";

export interface KprietLogoProps {
  variant?: "navy" | "white";
  className?: string;
}

export function KprietLogo({ variant = "navy", className = "" }: KprietLogoProps) {
  const colorClass = variant === "white" ? "text-brand-white" : "text-brand-navy";

  return (
    <div
      className={`inline-flex min-w-[140px] items-center gap-3 p-2.5 select-none ${colorClass} ${className}`.trim()}
      aria-label="KPR Institute of Engineering and Technology — Learn Beyond"
    >
      <div className="flex flex-col items-center shrink-0">
        <KprietSymbol variant={variant} size={38} decorative />
        <span className="mt-0.5 text-[9px] font-medium tracking-[0.06em] leading-none">
          Learn Beyond
        </span>
      </div>
      <div className="flex flex-col font-display font-bold text-[12px] sm:text-[13px] leading-[1.12] tracking-[-0.01em]">
        <span>KPR Institute of</span>
        <span>Engineering and</span>
        <span>Technology</span>
      </div>
    </div>
  );
}
