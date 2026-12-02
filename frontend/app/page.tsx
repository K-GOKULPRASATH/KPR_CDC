import Link from "next/link";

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
    <div className="min-h-screen flex flex-col bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
          <Link
            href="/"
            className="text-base font-semibold tracking-tight text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 rounded"
          >
            KPR-PIP
          </Link>
          <nav aria-label="Primary navigation" className="flex items-center gap-3">
            <Link
              href="/login"
              className="rounded-md px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500"
            >
              Sign in
            </Link>
            <Link
              href="/register"
              className="rounded-md bg-slate-900 px-3.5 py-1.5 text-sm font-medium text-white hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2"
            >
              Create account
            </Link>
          </nav>
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col justify-center px-6 py-16">
        <div className="max-w-2xl space-y-6">
          <p className="inline-flex items-center rounded-full border border-slate-200 bg-white px-3 py-1 text-xs font-medium text-slate-600">
            Placement &amp; Interview Preparation Platform
          </p>
          <h1 className="text-3xl font-semibold tracking-tight text-slate-900 sm:text-4xl">
            Structured placement readiness for students, faculty, and coordinators.
          </h1>
          <p className="text-base leading-relaxed text-slate-600">
            Access aptitude evaluations, coding practice environments, and cohort readiness
            tracking through a unified, role-aware workspace.
          </p>
          <div className="flex flex-wrap items-center gap-3 pt-2">
            <Link
              href="/login"
              className="inline-flex items-center justify-center rounded-md bg-slate-900 px-4 py-2.5 text-sm font-medium text-white shadow-xs transition-colors hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2"
            >
              Sign in to workspace
            </Link>
            <Link
              href="/register"
              className="inline-flex items-center justify-center rounded-md border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 shadow-xs transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500 focus-visible:ring-offset-2"
            >
              Register account
            </Link>
            <Link
              href="/dashboard"
              className="inline-flex items-center justify-center rounded-md px-3.5 py-2.5 text-sm font-medium text-slate-700 underline-offset-4 hover:text-slate-900 hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-slate-500"
            >
              Go to dashboard
            </Link>
          </div>
        </div>

        <section
          aria-label="Platform capabilities"
          className="mt-14 grid gap-4 sm:grid-cols-3"
        >
          {PLATFORM_PILLARS.map((pillar) => (
            <article
              key={pillar.title}
              className="rounded-lg border border-slate-200 bg-white p-5 shadow-xs"
            >
              <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
                {pillar.badge}
              </p>
              <h2 className="mt-2 text-base font-semibold text-slate-900">
                {pillar.title}
              </h2>
              <p className="mt-1.5 text-sm leading-relaxed text-slate-600">
                {pillar.description}
              </p>
            </article>
          ))}
        </section>
      </main>

      <footer className="border-t border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4 text-xs text-slate-500">
          <span>KPR-PIP Core Platform</span>
          <span>Sprint 1 — Authentication &amp; Role Access</span>
        </div>
      </footer>
    </div>
  );
}
