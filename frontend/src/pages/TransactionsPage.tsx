import {
  ArrowLeft,
  ArrowRight,
  Download,
  Search,
} from "lucide-react";
import { useEffect, useState } from "react";
import type {
  CategoryOptionResponse,
  TransactionHistoryResponse,
  TransactionPageResponse,
  TransactionQueryParams,
  TransactionStatus,
  TransactionType,
} from "../types/api";
import {
  exportTransactions,
  getTransactionCategories,
  getTransactions,
} from "../services/financialApi";
import { apiErrorMessage } from "../utils/apiErrorMessage";
import { formatCurrency } from "../utils/formatCurrency";
import { formatDateTime } from "../utils/formatDate";
import { TransactionDetailsDialog } from "../components/transactions/TransactionDetailsDialog";

const pageSize = 10;

interface Filters {
  search: string;
  from: string;
  to: string;
  type: TransactionType | "";
  status: TransactionStatus | "";
  categoryId: string;
}

const initialFilters: Filters = {
  search: "",
  from: "",
  to: "",
  type: "",
  status: "",
  categoryId: "",
};

function filterParams(filters: Filters): Omit<TransactionQueryParams, "page" | "size"> {
  const params: Omit<TransactionQueryParams, "page" | "size"> = {};
  const search = filters.search.trim();

  if (search) params.search = search;
  if (filters.from) params.from = filters.from;
  if (filters.to) params.to = filters.to;
  if (filters.type) params.type = filters.type as TransactionType;
  if (filters.status) params.status = filters.status as TransactionStatus;
  if (filters.categoryId) params.categoryId = Number(filters.categoryId);

  return params;
}

function statusClass(status: TransactionStatus) {
  if (status === "COMPLETED") return "bg-emerald-50 text-emerald-700";
  if (status === "FAILED") return "bg-red-50 text-red-700";
  return "bg-amber-50 text-amber-800";
}

function transactionLabel(transaction: TransactionHistoryResponse) {
  if (transaction.description?.trim()) return transaction.description;
  return transaction.type === "DEPOSIT" ? "Simulated deposit" : "Wallet transfer";
}

function parseType(value: string): Filters["type"] {
  return value === "DEPOSIT" || value === "TRANSFER" ? value : "";
}

function parseStatus(value: string): Filters["status"] {
  return value === "COMPLETED" || value === "PENDING" || value === "FAILED"
    ? value
    : "";
}

export function TransactionsPage() {
  const [filters, setFilters] = useState(initialFilters);
  const [page, setPage] = useState(0);
  const [pageData, setPageData] = useState<TransactionPageResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);
  const [categories, setCategories] = useState<CategoryOptionResponse[]>([]);
  const [categoryError, setCategoryError] = useState<string | null>(null);
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState<string | null>(null);
  const [selectedTransactionId, setSelectedTransactionId] = useState<string | null>(
    null,
  );

  const invalidDateRange =
    Boolean(filters.from && filters.to) && filters.from > filters.to;

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    getTransactionCategories(controller.signal)
      .then(setCategories)
      .catch((requestError: unknown) => {
        if (active && !controller.signal.aborted) {
          setCategoryError(apiErrorMessage(requestError));
        }
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, []);

  useEffect(() => {
    if (invalidDateRange) {
      setPageData(null);
      setError("The start date must be on or before the end date.");
      setIsLoading(false);
      return;
    }

    const controller = new AbortController();
    let active = true;
    setIsLoading(true);
    setError(null);

    const timeout = window.setTimeout(() => {
      getTransactions(
        { ...filterParams(filters), page, size: pageSize },
        controller.signal,
      )
        .then((response) => {
          if (active) setPageData(response);
        })
        .catch((requestError: unknown) => {
          if (active && !controller.signal.aborted) {
            setError(apiErrorMessage(requestError));
          }
        })
        .finally(() => {
          if (active) setIsLoading(false);
        });
    }, 250);

    return () => {
      active = false;
      window.clearTimeout(timeout);
      controller.abort();
    };
  }, [filters, invalidDateRange, page, retryVersion]);

  function updateFilter<K extends keyof Filters>(field: K, value: Filters[K]) {
    setPage(0);
    setFilters((current) => ({ ...current, [field]: value }));
  }

  async function handleExport() {
    if (invalidDateRange) {
      setExportError("The start date must be on or before the end date.");
      return;
    }

    setExporting(true);
    setExportError(null);
    try {
      const csv = await exportTransactions(filterParams(filters));
      const objectUrl = URL.createObjectURL(csv);
      const link = document.createElement("a");
      link.href = objectUrl;
      link.download = "transactions.csv";
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(objectUrl), 0);
    } catch (requestError: unknown) {
      setExportError(apiErrorMessage(requestError));
    } finally {
      setExporting(false);
    }
  }

  function clearFilters() {
    setFilters(initialFilters);
    setPage(0);
  }

  return (
    <main className="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
      <header className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-sm font-medium text-purple">Your activity</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight text-ink">
            Transactions
          </h1>
          <p className="mt-2 text-sm text-muted">
            Search, filter, and review your wallet activity.
          </p>
        </div>
        <button
          type="button"
          onClick={handleExport}
          disabled={exporting || invalidDateRange}
          className="inline-flex items-center justify-center gap-2 rounded-xl border border-line bg-white px-4 py-2.5 text-sm font-semibold text-ink shadow-sm hover:border-purple/40 hover:text-purple disabled:cursor-not-allowed disabled:opacity-60 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
        >
          <Download aria-hidden="true" size={17} />
          {exporting ? "Preparing CSV…" : "Export CSV"}
        </button>
      </header>

      {exportError ? (
        <div className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700" role="alert">
          {exportError}
        </div>
      ) : null}

      <section
        className="rounded-2xl border border-line bg-white p-4 shadow-sm sm:p-5"
        aria-label="Transaction filters"
      >
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-6">
          <label className="relative sm:col-span-2 xl:col-span-2">
            <span className="sr-only">Search transactions</span>
            <Search
              aria-hidden="true"
              size={17}
              className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400"
            />
            <input
              type="search"
              value={filters.search}
              onChange={(event) => updateFilter("search", event.target.value)}
              placeholder="Search descriptions, people, or categories"
              className="w-full rounded-xl border border-line bg-white py-2.5 pl-9 pr-3 text-sm text-ink outline-none placeholder:text-slate-400 focus:border-purple focus:ring-2 focus:ring-purple/15"
            />
          </label>

          <label className="space-y-1">
            <span className="text-xs font-medium text-muted">From date</span>
            <input
              type="date"
              value={filters.from}
              onChange={(event) => updateFilter("from", event.target.value)}
              className="w-full rounded-xl border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-purple focus:ring-2 focus:ring-purple/15"
            />
          </label>
          <label className="space-y-1">
            <span className="text-xs font-medium text-muted">To date</span>
            <input
              type="date"
              value={filters.to}
              onChange={(event) => updateFilter("to", event.target.value)}
              className="w-full rounded-xl border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-purple focus:ring-2 focus:ring-purple/15"
            />
          </label>
          <label className="space-y-1">
            <span className="text-xs font-medium text-muted">Category</span>
            <select
              value={filters.categoryId}
              onChange={(event) => updateFilter("categoryId", event.target.value)}
              disabled={Boolean(categoryError)}
              className="w-full rounded-xl border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-purple focus:ring-2 focus:ring-purple/15 disabled:opacity-60"
            >
              <option value="">All categories</option>
              {categories.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name}
                </option>
              ))}
            </select>
          </label>
          <label className="space-y-1">
            <span className="text-xs font-medium text-muted">Type</span>
            <select
              value={filters.type}
              onChange={(event) =>
                updateFilter("type", parseType(event.target.value))
              }
              className="w-full rounded-xl border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-purple focus:ring-2 focus:ring-purple/15"
            >
              <option value="">All types</option>
              <option value="DEPOSIT">Deposit</option>
              <option value="TRANSFER">Transfer</option>
            </select>
          </label>
          <label className="space-y-1">
            <span className="text-xs font-medium text-muted">Status</span>
            <select
              value={filters.status}
              onChange={(event) =>
                updateFilter("status", parseStatus(event.target.value))
              }
              className="w-full rounded-xl border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-purple focus:ring-2 focus:ring-purple/15"
            >
              <option value="">All statuses</option>
              <option value="COMPLETED">Completed</option>
              <option value="PENDING">Pending</option>
              <option value="FAILED">Failed</option>
            </select>
          </label>
          <div className="flex items-end sm:col-span-2 xl:col-span-6">
            <button
              type="button"
              onClick={clearFilters}
              disabled={
                Object.values(filters).every((value) => value === "") && page === 0
              }
              className="text-sm font-semibold text-purple hover:text-[#5849d3] disabled:cursor-not-allowed disabled:text-slate-400"
            >
              Clear filters
            </button>
          </div>
        </div>
        {categoryError ? (
          <p className="mt-3 text-sm text-red-700" role="alert">
            Categories could not be loaded: {categoryError}
          </p>
        ) : null}
      </section>

      {error ? (
        <div
          className="flex flex-col gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 sm:flex-row sm:items-center sm:justify-between"
          role="alert"
        >
          <span>{error}</span>
          {!invalidDateRange ? (
            <button
              type="button"
              onClick={() => setRetryVersion((value) => value + 1)}
              className="shrink-0 font-semibold underline underline-offset-2"
            >
              Try again
            </button>
          ) : null}
        </div>
      ) : null}

      <section className="overflow-hidden rounded-2xl border border-line bg-white shadow-sm">
        <div className="flex flex-col gap-1 border-b border-line px-5 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-6">
          <div>
            <h2 className="font-semibold tracking-tight text-ink">
              Transaction history
            </h2>
            <p className="mt-1 text-xs text-muted">
              {pageData
                ? `${pageData.totalElements.toLocaleString("en-IN")} matching transactions`
                : "Your private wallet activity"}
            </p>
          </div>
          {isLoading ? (
            <span className="text-xs font-medium text-muted" role="status">
              Loading transactions…
            </span>
          ) : null}
        </div>

        <div className="overflow-x-auto">
          <table className="w-full min-w-[850px] border-collapse text-left">
            <thead className="bg-page/70 text-xs font-semibold uppercase tracking-wide text-muted">
              <tr>
                <th scope="col" className="px-5 py-3 sm:px-6">Date</th>
                <th scope="col" className="px-4 py-3">Transaction ID</th>
                <th scope="col" className="px-4 py-3">Description</th>
                <th scope="col" className="px-4 py-3">Category</th>
                <th scope="col" className="px-4 py-3">Type</th>
                <th scope="col" className="px-4 py-3 text-right">Amount</th>
                <th scope="col" className="px-5 py-3 sm:px-6">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {pageData?.content.map((transaction) => {
                const incoming = transaction.direction === "INCOMING";
                return (
                  <tr
                    key={transaction.transactionId}
                    className="transition-colors hover:bg-page/60"
                  >
                    <td className="whitespace-nowrap px-5 py-4 text-sm text-muted sm:px-6">
                      {formatDateTime(transaction.timestamp)}
                    </td>
                    <td className="px-4 py-4">
                      <button
                        type="button"
                        onClick={() =>
                          setSelectedTransactionId(transaction.transactionId)
                        }
                        className="font-mono text-xs font-semibold text-purple hover:underline focus-visible:rounded-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
                        aria-label={`View transaction ${transaction.transactionId}`}
                      >
                        {transaction.transactionId.slice(0, 8)}…
                      </button>
                    </td>
                    <td className="max-w-64 px-4 py-4">
                      <p className="truncate text-sm font-medium text-ink">
                        {transactionLabel(transaction)}
                      </p>
                      <p className="mt-1 text-xs text-muted">
                        {incoming ? "Incoming" : "Outgoing"}
                      </p>
                    </td>
                    <td className="px-4 py-4 text-sm text-muted">
                      {transaction.category ?? "Uncategorized"}
                    </td>
                    <td className="px-4 py-4 text-sm text-muted">
                      {transaction.type === "DEPOSIT" ? "Deposit" : "Transfer"}
                    </td>
                    <td
                      className={`whitespace-nowrap px-4 py-4 text-right text-sm font-semibold ${
                        incoming ? "text-emerald-700" : "text-ink"
                      }`}
                    >
                      {incoming ? "+" : "−"}
                      {formatCurrency(transaction.amount)}
                    </td>
                    <td className="px-5 py-4 sm:px-6">
                      <span
                        className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${statusClass(transaction.status)}`}
                      >
                        {transaction.status.toLowerCase()}
                      </span>
                    </td>
                  </tr>
                );
              })}
              {isLoading && !pageData ? (
                <tr>
                  <td colSpan={7} className="px-6 py-14 text-center text-sm text-muted">
                    Loading your transactions…
                  </td>
                </tr>
              ) : null}
              {!isLoading && !error && pageData?.content.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-6 py-14 text-center">
                    <p className="text-sm font-semibold text-ink">
                      No transactions match these filters
                    </p>
                    <p className="mt-1 text-sm text-muted">
                      Try a different search or clear the selected filters.
                    </p>
                  </td>
                </tr>
              ) : null}
              {!isLoading && !pageData && error && !invalidDateRange ? (
                <tr>
                  <td colSpan={7} className="px-6 py-14 text-center text-sm text-muted">
                    Transaction history is unavailable right now.
                  </td>
                </tr>
              ) : null}
            </tbody>
          </table>
        </div>

        {pageData && pageData.totalPages > 0 ? (
          <footer className="flex items-center justify-between gap-3 border-t border-line px-5 py-4 sm:px-6">
            <p className="text-xs text-muted sm:text-sm">
              Page {pageData.page + 1} of {pageData.totalPages}
            </p>
            <div className="flex gap-2">
              <button
                type="button"
                onClick={() => setPage((current) => Math.max(0, current - 1))}
                disabled={pageData.page === 0 || isLoading}
                className="inline-flex items-center gap-1.5 rounded-lg border border-line px-3 py-2 text-sm font-medium text-ink hover:bg-page disabled:cursor-not-allowed disabled:opacity-50"
              >
                <ArrowLeft aria-hidden="true" size={15} />
                Previous
              </button>
              <button
                type="button"
                onClick={() => setPage((current) => current + 1)}
                disabled={pageData.last || isLoading}
                className="inline-flex items-center gap-1.5 rounded-lg border border-line px-3 py-2 text-sm font-medium text-ink hover:bg-page disabled:cursor-not-allowed disabled:opacity-50"
              >
                Next
                <ArrowRight aria-hidden="true" size={15} />
              </button>
            </div>
          </footer>
        ) : null}
      </section>

      <TransactionDetailsDialog
        transactionId={selectedTransactionId}
        onClose={() => setSelectedTransactionId(null)}
      />
    </main>
  );
}
