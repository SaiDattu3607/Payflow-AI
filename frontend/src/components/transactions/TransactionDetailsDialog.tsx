import { X } from "lucide-react";
import { useEffect, useState } from "react";
import type { TransactionHistoryResponse } from "../../types/api";
import { getTransaction } from "../../services/financialApi";
import { apiErrorMessage } from "../../utils/apiErrorMessage";
import { formatCurrency } from "../../utils/formatCurrency";
import { formatDateTime } from "../../utils/formatDate";

interface TransactionDetailsDialogProps {
  transactionId: string | null;
  onClose: () => void;
}

function DetailRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex flex-col gap-1 border-b border-line py-3 last:border-0 sm:flex-row sm:justify-between sm:gap-4">
      <dt className="text-xs font-medium text-muted">{label}</dt>
      <dd className="break-all text-sm font-medium text-ink sm:text-right">
        {value}
      </dd>
    </div>
  );
}

export function TransactionDetailsDialog({
  transactionId,
  onClose,
}: TransactionDetailsDialogProps) {
  const [transaction, setTransaction] =
    useState<TransactionHistoryResponse | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!transactionId) {
      setTransaction(null);
      setError(null);
      setIsLoading(false);
      return;
    }

    const controller = new AbortController();
    let active = true;
    setTransaction(null);
    setError(null);
    setIsLoading(true);

    getTransaction(transactionId, controller.signal)
      .then((response) => {
        if (active) setTransaction(response);
      })
      .catch((requestError: unknown) => {
        if (active && !controller.signal.aborted) {
          setError(apiErrorMessage(requestError));
        }
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [transactionId]);

  if (!transactionId) return null;

  const participant = (name: string, email: string) => `${name} (${email})`;

  return (
    <div
      className="fixed inset-0 z-[70] flex items-end justify-center bg-ink/40 p-0 sm:items-center sm:p-4"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="transaction-detail-title"
        className="max-h-[90vh] w-full overflow-y-auto rounded-t-2xl bg-white p-5 shadow-xl sm:max-w-lg sm:rounded-2xl sm:p-6"
      >
        <header className="flex items-start justify-between gap-4">
          <div>
            <p className="text-sm font-medium text-purple">Transaction details</p>
            <h2
              id="transaction-detail-title"
              className="mt-1 font-mono text-sm font-semibold text-ink"
            >
              {transactionId}
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close transaction details"
            className="rounded-lg p-2 text-muted hover:bg-page hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
          >
            <X aria-hidden="true" size={18} />
          </button>
        </header>

        {isLoading ? (
          <div className="py-12 text-center text-sm text-muted" role="status">
            Loading transaction details…
          </div>
        ) : null}
        {error ? (
          <div className="mt-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">
            {error}
          </div>
        ) : null}
        {transaction ? (
          <>
            <div className="mt-5 rounded-xl bg-page px-4 py-4">
              <p className="text-xs font-medium text-muted">
                {transaction.direction === "INCOMING" ? "Received" : "Sent"}
              </p>
              <p className="mt-1 text-2xl font-semibold tracking-tight text-ink">
                {transaction.direction === "INCOMING" ? "+" : "−"}
                {formatCurrency(transaction.amount)}
              </p>
              <p className="mt-1 text-xs text-muted">
                {transaction.status.toLowerCase()}
              </p>
            </div>
            <dl className="mt-4">
              <DetailRow
                label="Date and time"
                value={formatDateTime(transaction.timestamp)}
              />
              <DetailRow label="Type" value={transaction.type} />
              <DetailRow
                label="Sender"
                value={
                  transaction.sender
                    ? participant(
                        transaction.sender.name,
                        transaction.sender.email,
                      )
                    : "Simulated wallet deposit"
                }
              />
              <DetailRow
                label="Receiver"
                value={
                  transaction.receiver
                    ? participant(
                        transaction.receiver.name,
                        transaction.receiver.email,
                      )
                    : "—"
                }
              />
              <DetailRow
                label="Description"
                value={transaction.description || "No description"}
              />
              <DetailRow
                label="Category"
                value={transaction.category || "Uncategorized"}
              />
              <DetailRow label="Status" value={transaction.status} />
            </dl>
          </>
        ) : null}
      </section>
    </div>
  );
}
