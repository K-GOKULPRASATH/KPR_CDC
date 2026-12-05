import React from "react";
import Image from "next/image";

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
  const resolvedSize = decorative ? size : Math.max(size, 48);
  const variantClass = variant === "white" ? "brightness-0 invert" : "";
  const minSizeClass = decorative ? "" : "min-w-[48px] min-h-[48px]";

  return (
    <Image
      src="/brand/KPRIET Logo.png"
      alt={decorative ? "" : "KPRIET Emblem"}
      width={resolvedSize}
      height={resolvedSize}
      aria-hidden={decorative ? true : undefined}
      className={`object-contain shrink-0 ${minSizeClass} ${variantClass} ${className}`
        .replace(/\s+/g, " ")
        .trim()}
    />
  );
}
