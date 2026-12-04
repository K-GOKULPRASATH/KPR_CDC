import React from "react";

export interface KprietSymbolProps {
  variant?: "navy" | "white";
  className?: string;
  size?: number;
  decorative?: boolean;
}

export function KprietSymbol({
  variant = "navy",
  className = "",
  size = 48,
  decorative = false,
}: KprietSymbolProps) {
  const strokeColor = variant === "white" ? "#FFFFFF" : "#1E2843";
  const resolvedSize = decorative ? size : Math.max(size, 48);

  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 120 120"
      width={resolvedSize}
      height={resolvedSize}
      fill="none"
      role={decorative ? undefined : "img"}
      aria-label={decorative ? undefined : "KPRIET Emblem"}
      aria-hidden={decorative ? true : undefined}
      className={`shrink-0 ${decorative ? "" : "min-w-[48px] min-h-[48px]"} ${className}`.trim()}
    >
      <g
        stroke={strokeColor}
        strokeWidth="5.2"
        strokeLinecap="round"
        strokeLinejoin="round"
      >
        <path d="M58 64 C44 64, 20 56, 20 38 C20 25, 34 22, 46 34 C53 41, 57 52, 58 64 Z" />
        <path d="M58 58 C46 44, 41 24, 52 15 C61 10, 66 26, 61 52" />
        <path d="M61 52 C68 28, 81 14, 92 20 C102 26, 94 46, 70 57" />
        <path d="M66 58 C84 52, 102 56, 102 70 C102 82, 86 85, 68 74" />
        <path d="M62 72 C75 82, 82 95, 72 103 C63 109, 57 96, 60 76" />
        <path d="M58 64 C54 78, 42 92, 34 86 C26 80, 36 66, 56 66" />
        <path d="M60 66 C60 82, 59 97, 56 108" />
      </g>
    </svg>
  );
}
