import { Suspense } from "react";
import type { Metadata } from "next";
import { Barlow, Barlow_Semi_Condensed, Geist_Mono } from "next/font/google";
import { AuthProvider } from "@/modules/auth/hooks/AuthProvider";
import "./globals.css";

const barlow = Barlow({
  variable: "--font-barlow",
  subsets: ["latin"],
  weight: ["300", "400", "500", "700"],
});

const barlowCondensed = Barlow_Semi_Condensed({
  variable: "--font-barlow-condensed",
  subsets: ["latin"],
  weight: "700",
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: {
    default: "KPRIET Coimbatore",
    template: "%s | KPRIET Coimbatore",
  },
  description:
    "KPR Institute of Engineering and Technology — Placement & Interview Preparation Platform for aptitude assessments, coding practice, and cohort readiness.",
  icons: {
    icon: [{ url: "/brand/kpriet-favicon.svg", type: "image/svg+xml" }],
    shortcut: "/brand/kpriet-favicon.svg",
  },
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="en"
      className={`${barlow.variable} ${barlowCondensed.variable} ${geistMono.variable} h-full antialiased`}
    >
      <body className="min-h-full flex flex-col bg-brand-mist text-brand-navy font-sans">
        <Suspense fallback={<div className="min-h-screen bg-brand-mist" aria-hidden="true" />}>
          <AuthProvider>{children}</AuthProvider>
        </Suspense>
      </body>
    </html>
  );
}
