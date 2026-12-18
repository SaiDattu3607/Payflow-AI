import { WalletCards } from "lucide-react";
import type { WalletResponse } from "../../types/api";
import { formatCurrency } from "../../utils/formatCurrency";

export function BalanceCard({ wallet }: { wallet: WalletResponse }) {
  return (
    <section className="relative overflow-hidden rounded-2xl bg-ink p-6 text-white shadow-[0_14px_36px_rgba(23,33,58,0.14)] sm:p-8">
      <div className="flex items-start justify-between gap-4">
        <div>
          <p className="text-sm font-medium text-white/70">Available balance</p>
          <p className="mt-4 text-3xl font-semibold tracking-tight sm:text-4xl">
            {formatCurrency(wallet.balance, wallet.currency)}
          </p>
        </div>
        <span className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-white/10">
          <WalletCards aria-hidden="true" size={22} />
        </span>
      </div>
      <div className="mt-7 flex items-center justify-between border-t border-white/15 pt-4 text-xs text-white/65">
        <span>Simulated wallet</span>
        <span>{wallet.currency}</span>
      </div>
    </section>
  );
}
