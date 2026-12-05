import React from "react";
import Image from "next/image";

export interface KprietLogoProps {
  variant?: "navy" | "white";
  className?: string;
}

export function KprietLogo({ variant = "navy", className = "" }: KprietLogoProps) {
  const src =
    variant === "white"
      ? "/brand/KPRIET Logo White Full Name.png"
      : "/brand/KPRIET Logo Dark Full Name.png";

  return (
    <div
      className={`inline-flex min-w-[140px] items-center p-2.5 select-none ${className}`.trim()}
    >
      <div className="relative h-12 w-[180px] shrink-0 overflow-hidden sm:h-[52px] sm:w-[196px]">
        <Image
          src={src}
          alt="KPR Institute of Engineering and Technology — Learn Beyond"
          fill
          sizes="(min-width: 640px) 196px, 180px"
          className="object-cover object-center"
          priority
        />
      </div>
    </div>
  );
}
