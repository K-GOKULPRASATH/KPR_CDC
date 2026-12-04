import Link from "next/link";
import { BrandFooter } from "@/components/brand/BrandFooter";
import { BrandHeader } from "@/components/brand/BrandHeader";
import { InfiniteFlowerBackdrop } from "@/components/brand/InfiniteFlowerBackdrop";

const PLATFORM_PILLARS = [
  {
    title: "Aptitude & Proctored Assessments",
    description:
      "Timed quantitative, logical, and verbal evaluations aligned with campus recruitment benchmarks.",
    badge: "Module 01",
  },
  {
    title: "Coding Practice Compiler",
    description:
      "Interactive multi-language problem solving with automated test case feedback and runtime metrics.",
    badge: "Module 02",
  },
  {
    title: "Cohort Readiness & Analytics",
    description:
      "Role-based visibility for students, faculty mentors, and placement coordinators.",
    badge: "Module 03",
  },
] as const;

export default function HomePage() {
  return (
    <div className="min-h-screen flex flex-col bg-brand-mist text-brand-navy">
      <BrandHeader subtitle="Placement & Interview Preparation Platform" maxWidthClass="max-w-5xl">
        <nav aria-label="Primary navigation" className="flex items-center gap-3">
          <Link
            href="/login"
            className="rounded-md px-3 py-1.5 text-sm font-medium text-brand-white transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
          >
            Sign in
          </Link>
          <Link
            href="/register"
            className="rounded-md bg-brand-deep-teal px-3.5 py-1.5 text-sm font-medium text-brand-white transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
          >
            Create account
          </Link>
        </nav>
      </BrandHeader>

      <section className="relative overflow-hidden bg-brand-navy text-brand-white">
        <div className="pointer-events-none absolute inset-y-0 right-0 hidden w-full max-w-xl items-center justify-end pr-6 lg:flex">
          <InfiniteFlowerBackdrop className="w-full max-w-lg" />
        </div>
        <div className="relative mx-auto max-w-5xl px-6 py-14 sm:py-16">
          <div className="max-w-2xl space-y-5">
            <p className="inline-flex items-center border-l-2 border-brand-foil-gold pl-3 text-[11px] font-medium uppercase tracking-[0.15em] text-brand-foil-gold">
              KPRIET Placement &amp; Interview Preparation Platform
            </p>
            <h1 className="font-display text-3xl font-bold leading-[1.1] tracking-[-0.03em] text-brand-white sm:text-4xl">
              Structured placement readiness for students, faculty, and coordinators.
            </h1>
            <p className="max-w-[65ch] text-base leading-[1.55] text-brand-foil-silver">
              Access aptitude evaluations, coding practice environments, and cohort readiness
              tracking through a unified, role-aware institutional workspace.
            </p>
            <div className="flex flex-wrap items-center gap-3 pt-2">
              <Link
                href="/login"
                className="inline-flex items-center justify-center rounded-md bg-brand-deep-teal px-4 py-2.5 text-sm font-medium text-brand-white shadow-xs transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold focus-visible:ring-offset-2 focus-visible:ring-offset-brand-navy"
              >
                Sign in to workspace
              </Link>
              <Link
                href="/register"
                className="inline-flex items-center justify-center rounded-md border border-brand-foil-silver bg-transparent px-4 py-2.5 text-sm font-medium text-brand-white transition-colors hover:bg-brand-navy-80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold focus-visible:ring-offset-2 focus-visible:ring-offset-brand-navy"
              >
                Register account
              </Link>
              <Link
                href="/dashboard"
                className="inline-flex items-center justify-center rounded-md px-3.5 py-2.5 text-sm font-medium text-brand-foil-gold underline-offset-4 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-foil-gold"
              >
                Go to dashboard
              </Link>
            </div>
          </div>
        </div>
      </section>

      <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col justify-center px-6 py-12">
        <section aria-label="Platform capabilities" className="grid gap-5 sm:grid-cols-3">
          {PLATFORM_PILLARS.map((pillar) => (
            <article
              key={pillar.title}
              className="rounded-lg border border-brand-navy-20 border-t-2 border-t-brand-navy bg-brand-white p-5 shadow-xs"
            >
              <p className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-deep-teal">
                {pillar.badge}
              </p>
              <h2 className="mt-2 font-display text-lg font-bold tracking-[-0.01em] text-brand-navy">
                {pillar.title}
              </h2>
              <p className="mt-1.5 text-sm leading-[1.55] text-brand-slate">
                {pillar.description}
              </p>
            </article>
          ))}
        </section>
      </main>

      <BrandFooter maxWidthClass="max-w-5xl" />
    </div>
  );
}
