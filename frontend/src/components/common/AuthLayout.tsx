import { ShieldCheck } from "lucide-react";
import type { ReactNode } from "react";
import { BrandMark } from "./BrandMark";

export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <div className="min-h-screen bg-page text-ink">
      <div className="mx-auto flex min-h-screen max-w-7xl flex-col px-5 sm:px-8">
        <header className="flex h-20 shrink-0 items-center">
          <BrandMark />
        </header>

        <div className="grid flex-1 items-center gap-10 pb-10 lg:grid-cols-[1fr_0.86fr] lg:gap-16">
          <aside className="hidden max-w-xl lg:block">
            <p className="text-xs font-semibold uppercase tracking-[0.18em] text-purple">
              Your money, in focus
            </p>
            <h1 className="mt-5 text-5xl font-semibold leading-[1.12] tracking-tight text-ink">
              A clearer relationship with your money.
            </h1>
            <p className="mt-6 max-w-md text-base leading-7 text-muted">
              Keep your simulated wallet and spending insights in one calm,
              straightforward place.
            </p>
            <div className="mt-10 flex max-w-md items-start gap-3 rounded-2xl border border-line bg-white/80 p-4">
              <ShieldCheck
                aria-hidden="true"
                className="mt-0.5 shrink-0 text-blue"
                size={20}
              />
              <p className="text-sm leading-6 text-muted">
                PayFlow AI is a demonstration wallet. All funds are simulated;
                no real payments are processed.
              </p>
            </div>
          </aside>

          <main className="mx-auto w-full max-w-md rounded-3xl border border-line bg-surface p-6 shadow-[0_16px_50px_rgba(23,33,58,0.07)] sm:p-9">
            {children}
          </main>
        </div>

        <footer className="pb-6 text-center text-xs text-muted">
          Demo environment · INR wallet funds are simulated
        </footer>
      </div>
    </div>
  );
}
