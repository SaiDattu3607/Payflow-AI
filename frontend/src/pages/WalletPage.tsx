import { ArrowDownToLine, ArrowUpFromLine } from "lucide-react";
import { BalanceCard } from "../components/dashboard/BalanceCard";
import { RecentTransactions } from "../components/dashboard/RecentTransactions";
import { useFinancialActions } from "../context/FinancialActionContext";
import { useWalletData } from "../hooks/useWalletData";

export function WalletPage() {
  const { data, isLoading, error, retry } = useWalletData();
  const { openAction } = useFinancialActions();

  return (
    <main className="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
      <header className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-sm font-medium text-purple">Your money</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight text-ink">
            My Wallet
          </h1>
          <p className="mt-2 text-sm text-muted">
            View your simulated balance and wallet activity.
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

      {!data && isLoading ? (
        <div className="space-y-5" role="status" aria-label="Loading wallet">
          <div className="h-52 animate-pulse rounded-2xl bg-slate-200" />
          <div className="h-96 animate-pulse rounded-2xl bg-slate-200" />
        </div>
      ) : null}

      {!data && !isLoading && error ? (
        <section className="rounded-2xl border border-line bg-white px-6 py-10 text-center">
          <p className="font-medium text-ink">Your wallet could not load.</p>
          <p className="mt-2 text-sm text-muted">
            Retry when the backend is available.
          </p>
        </section>
      ) : null}

      {data ? (
        <>
          <div className="max-w-2xl">
            <BalanceCard wallet={data.wallet} />
          </div>
          <RecentTransactions
            transactions={data.recentTransactions.content}
            currency={data.wallet.currency}
            title="Wallet activity"
            showAllLink={false}
          />
        </>
      ) : null}
    </main>
  );
}
