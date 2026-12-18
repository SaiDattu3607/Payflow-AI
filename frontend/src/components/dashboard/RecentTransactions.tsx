import { ArrowDownLeft, ArrowUpRight, CircleDollarSign } from "lucide-react";
import { Link } from "react-router-dom";
import type { TransactionHistoryResponse } from "../../types/api";
import { formatCurrency } from "../../utils/formatCurrency";
import { formatDateTime } from "../../utils/formatDate";

interface RecentTransactionsProps {
  transactions: TransactionHistoryResponse[];
  currency: string;
  title?: string;
  showAllLink?: boolean;
}

function transactionSubtitle(transaction: TransactionHistoryResponse) {
  if (transaction.type === "DEPOSIT") {
    return transaction.description || "Simulated deposit";
  }

  const person =
    transaction.direction === "OUTGOING"
      ? transaction.receiver
      : transaction.sender;
  const name = person?.name ?? person?.email;

  return name
    ? `${transaction.direction === "OUTGOING" ? "To" : "From"} ${name}`
    : transaction.description || "Wallet transfer";
}

export function RecentTransactions({
  transactions,
  currency,
  title = "Recent activity",
  showAllLink = true,
}: RecentTransactionsProps) {
  return (
    <section className="rounded-2xl border border-line bg-white shadow-sm">
      <header className="flex items-center justify-between gap-4 border-b border-line px-5 py-4 sm:px-6">
        <h2 className="font-semibold tracking-tight text-ink">{title}</h2>
        {showAllLink ? (
          <Link
            to="/transactions"
            className="text-sm font-medium text-purple hover:text-[#5849d3] focus-visible:rounded-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
          >
            View all
          </Link>
        ) : null}
      </header>

      {transactions.length === 0 ? (
        <div className="px-6 py-12 text-center">
          <span className="mx-auto flex size-11 items-center justify-center rounded-full bg-page text-muted">
            <CircleDollarSign aria-hidden="true" size={21} />
          </span>
          <p className="mt-4 text-sm font-medium text-ink">No activity yet</p>
          <p className="mt-1 text-sm text-muted">
            Deposits and transfers will appear here.
          </p>
        </div>
      ) : (
        <ul className="divide-y divide-line">
          {transactions.map((transaction) => {
            const outgoing = transaction.direction === "OUTGOING";
            const Icon =
              transaction.type === "DEPOSIT"
                ? ArrowDownLeft
                : outgoing
                  ? ArrowUpRight
                  : ArrowDownLeft;

            return (
              <li
                key={transaction.transactionId}
                className="flex items-center gap-3 px-5 py-4 sm:gap-4 sm:px-6"
              >
                <span
                  className={`flex size-10 shrink-0 items-center justify-center rounded-full ${
                    outgoing
                      ? "bg-orange-50 text-orange-700"
                      : "bg-emerald-50 text-emerald-700"
                  }`}
                >
                  <Icon aria-hidden="true" size={18} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-medium text-ink">
                    {transaction.description ||
                      (transaction.type === "DEPOSIT"
                        ? "Simulated deposit"
                        : "Wallet transfer")}
                  </p>
                  <p className="mt-1 truncate text-xs text-muted">
                    {transactionSubtitle(transaction)} ·{" "}
                    {formatDateTime(transaction.timestamp)}
                  </p>
                </div>
                <div className="shrink-0 text-right">
                  <p
                    className={`text-sm font-semibold ${
                      outgoing ? "text-ink" : "text-emerald-700"
                    }`}
                  >
                    {outgoing ? "−" : "+"}
                    {formatCurrency(transaction.amount, currency)}
                  </p>
                  <p className="mt-1 text-xs text-muted">
                    {transaction.status.toLowerCase()}
                  </p>
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
