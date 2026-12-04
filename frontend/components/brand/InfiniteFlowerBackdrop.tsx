import React from "react";

export interface InfiniteFlowerBackdropProps {
  className?: string;
}

export function InfiniteFlowerBackdrop({ className = "" }: InfiniteFlowerBackdropProps) {
  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none select-none opacity-[0.14] print:hidden ${className}`.trim()}
    >
      <svg
        xmlns="http://www.w3.org/2000/svg"
        viewBox="0 0 800 320"
        fill="none"
        className="w-full h-auto"
        preserveAspectRatio="xMidYMid meet"
      >
        <g stroke="#FFFFFF" strokeLinecap="round" strokeLinejoin="round">
          <path
            d="M400 160 C310 55, 110 40, 88 156 C66 272, 275 280, 400 160 C525 40, 734 48, 712 164 C690 280, 490 265, 400 160 Z"
            strokeWidth="6"
          />
          <path
            d="M400 160 C330 82, 165 72, 146 158 C127 244, 295 250, 400 160 C505 70, 673 76, 654 162 C635 248, 470 238, 400 160 Z"
            strokeWidth="3.5"
            strokeOpacity="0.72"
          />
          <path
            d="M400 160 C376 112, 370 46, 400 32 C430 46, 424 112, 400 160 C424 208, 430 274, 400 288 C370 274, 376 208, 400 160 Z"
            strokeWidth="3.5"
            strokeOpacity="0.72"
          />
        </g>
      </svg>
    </div>
  );
}
