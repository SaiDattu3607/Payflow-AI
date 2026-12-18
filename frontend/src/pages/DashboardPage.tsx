import { ArrowDownToLine, ArrowUpFromLine, Minus, TrendingUp } from "lucide-react";
import { lazy, Suspense } from "react";
import { BalanceCard } from "../components/dashboard/BalanceCard";
import { DashboardSkeleton } from "../components/dashboard/DashboardSkeleton";
import { RecentTransactions } from "../components/dashboard/RecentTransactions";
import { StatCard } from "../components/dashboard/StatCard";
import { useFinancialActions } from "../context/FinancialActionContext";
import { useDashboardData } from "../hooks/useDashboardData";
import { formatCurrency } from "../utils/formatCurrency";

const SpendingChart = lazy(() =>
  import("../components/dashboard/SpendingChart").then(({ SpendingChart }) => ({
    default: SpendingChart,
  })),
);

export function DashboardPage() {
  const { data, isLoading, error, retry } = useDashboardData();
  const { openAction } = useFinancialActions();

  return (
    <main className="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
      <header className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-sm font-medium text-purple">Your finances</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight text-ink">
            Overview
          </h1>
          <p className="mt-2 text-sm text-muted">
            A current view of your simulated wallet and this month&apos;s activity.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => openAction("deposit")}
            className="inline-flex items-center gap-2 rounded-xl border border-line bg-white px-4 py-2.5 text-sm font-semibold text-ink shadow-sm hover:border-purple/40 hover:text-purple focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
          >
            <ArrowDownToLine aria-hidden="true" size={17} />
            Deposit
          </button>
          <button
            type="button"
            onClick={() => openAction("transfer")}
            className="inline-flex items-center gap-2 rounded-xl bg-purple px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
          >
            <ArrowUpFromLine aria-hidden="true" size={17} />
            Transfer
          </button>
        </div>
      </header>

      {error ? (
        <div
          className="flex flex-col gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 sm:flex-row sm:items-center sm:justify-between"
          role="alert"
        >
          <span>{error}</span>
          <button
            type="button"
            onClick={retry}
            className="shrink-0 font-semibold underline underline-offset-2"
          >
            Try again
          </button>
        </div>
      ) : null}

      {!data && isLoading ? <DashboardSkeleton /> : null}

      {!data && !isLoading && error ? (
        <section className="rounded-2xl border border-line bg-white px-6 py-10 text-center">
          <p className="font-medium text-ink">Your overview could not load.</p>
          <p className="mt-2 text-sm text-muted">
            Your wallet information will appear when the backend is available.
          </p>
        </section>
      ) : null}

      {data ? (
        <>
          <BalanceCard wallet={data.wallet} />

          <section
            className="grid gap-4 sm:grid-cols-3"
            aria-label="Monthly summary"
          >
            <StatCard
              label="Monthly income"
              value={formatCurrency(
                data.summary.totalIncome,
                data.wallet.currency,
              )}
              icon={ArrowDownToLine}
              tone="green"
              detail="Deposits this month"
            />
            <StatCard
              label="Monthly spending"
              value={formatCurrency(
                data.summary.totalSpending,
                data.wallet.currency,
              )}
              icon={ArrowUpFromLine}
              tone="purple"
              detail="Outgoing transfers this month"
            />
            <StatCard
              label="Monthly net"
              value={formatCurrency(
                data.summary.netAmount,
                data.wallet.currency,
              )}
              icon={data.summary.netAmount < 0 ? Minus : TrendingUp}
              tone="blue"
              detail={`Based on ${data.summary.transactionCount} completed transactions`}
            />
          </section>

          <div className="grid items-start gap-5 xl:grid-cols-[1.05fr_0.95fr]">
            <RecentTransactions
              transactions={data.recentTransactions.content}
              currency={data.wallet.currency}
            />
            <Suspense
              fallback={
                <div
                  className="h-80 animate-pulse rounded-2xl bg-slate-200"
                  aria-label="Loading spending chart"
                  role="status"
                />
              }
            >
              <SpendingChart
                categories={data.categories.categories}
                currency={data.wallet.currency}
              />
            </Suspense>
          </div>
        </>
      ) : null}
    </main>
  );
}
