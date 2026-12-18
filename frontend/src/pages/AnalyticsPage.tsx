import {
  Activity,
  ArrowDownToLine,
  ArrowUpFromLine,
  Minus,
  TrendingUp,
} from "lucide-react";
import {
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { useEffect, useState } from "react";
import { StatCard } from "../components/dashboard/StatCard";
import {
  getAnalyticsSummary,
  getCategorySpending,
  getMonthlyTrend,
} from "../services/financialApi";
import type {
  AnalyticsSummaryResponse,
  CategorySpendingResponse,
  MonthlyTrendResponse,
} from "../types/api";
import { apiErrorMessage } from "../utils/apiErrorMessage";
import { currentMonth } from "../utils/currentMonth";
import { formatCurrency } from "../utils/formatCurrency";

const chartColors = ["#6b5ce7", "#3779d8", "#2c9b78", "#e7a23b", "#d56a83"];

interface AnalyticsData {
  summary: AnalyticsSummaryResponse;
  categories: CategorySpendingResponse;
  trend: MonthlyTrendResponse;
}

function monthLabel(value: string) {
  const date = new Date(`${value}-01T00:00:00Z`);
  return new Intl.DateTimeFormat("en-IN", {
    month: "short",
    year: "numeric",
    timeZone: "UTC",
  }).format(date);
}

function changeLabel(value: number | null, previousMonth: string) {
  if (value === null) return `No baseline for ${monthLabel(previousMonth)}`;
  const sign = value > 0 ? "+" : "";
  return `${sign}${value.toFixed(2)}% vs ${monthLabel(previousMonth)}`;
}

function LoadingPanel() {
  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4" role="status" aria-label="Loading analytics">
      <div className="h-36 animate-pulse rounded-2xl bg-slate-200" />
      <div className="h-36 animate-pulse rounded-2xl bg-slate-200" />
      <div className="h-36 animate-pulse rounded-2xl bg-slate-200" />
      <div className="h-36 animate-pulse rounded-2xl bg-slate-200" />
      <div className="h-80 animate-pulse rounded-2xl bg-slate-200 sm:col-span-2" />
      <div className="h-80 animate-pulse rounded-2xl bg-slate-200 sm:col-span-2" />
    </div>
  );
}

export function AnalyticsPage() {
  const [month, setMonth] = useState(currentMonth);
  const [data, setData] = useState<AnalyticsData | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    setData(null);
    setIsLoading(true);
    setError(null);

    Promise.all([
      getAnalyticsSummary(month, controller.signal),
      getCategorySpending(month, controller.signal),
      getMonthlyTrend(6, month, controller.signal),
    ])
      .then(([summary, categories, trend]) => {
        if (active) setData({ summary, categories, trend });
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
  }, [month, retryVersion]);

  const categoryTotal =
    data?.categories.categories.reduce(
      (total, category) => total + category.amount,
      0,
    ) ?? 0;
  const highestCategory =
    data?.categories.categories.reduce<
      (typeof data.categories.categories)[number] | null
    >((highest, category) => {
      if (!highest || category.amount > highest.amount) return category;
      return highest;
    }, null) ?? null;
  const hasTrendData =
    data?.trend.trend.some((entry) => entry.income > 0 || entry.spending > 0) ??
    false;

  return (
    <main className="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
      <header className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-sm font-medium text-purple">Understand your money</p>
          <h1 className="mt-1 text-2xl font-semibold tracking-tight text-ink">
            Analytics
          </h1>
          <p className="mt-2 text-sm text-muted">
            Actual income, outgoing transfers, and spending patterns from your wallet.
          </p>
        </div>
        <label className="flex flex-col gap-1.5 text-xs font-medium text-muted">
          Select month
          <input
            type="month"
            value={month}
            onChange={(event) => setMonth(event.target.value)}
            className="rounded-xl border border-line bg-white px-3 py-2.5 text-sm text-ink outline-none focus:border-purple focus:ring-2 focus:ring-purple/15"
          />
        </label>
      </header>

      {error ? (
        <div
          className="flex flex-col gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700 sm:flex-row sm:items-center sm:justify-between"
          role="alert"
        >
          <span>{error}</span>
          <button
            type="button"
            onClick={() => setRetryVersion((value) => value + 1)}
            className="shrink-0 font-semibold underline underline-offset-2"
          >
            Try again
          </button>
        </div>
      ) : null}

      {isLoading && !data ? <LoadingPanel /> : null}

      {!isLoading && !data && error ? (
        <section className="rounded-2xl border border-line bg-white px-6 py-12 text-center">
          <p className="font-semibold text-ink">Analytics could not be loaded.</p>
          <p className="mt-2 text-sm text-muted">
            Your figures will appear when the backend is available.
          </p>
        </section>
      ) : null}

      {data ? (
        <>
          <section
            className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4"
            aria-label={`${monthLabel(data.summary.month)} financial summary`}
          >
            <StatCard
              label="Income"
              value={formatCurrency(data.summary.totalIncome)}
              icon={ArrowDownToLine}
              tone="green"
              detail={`Deposits · ${changeLabel(data.summary.incomeChangePercent, data.summary.previousMonth)}`}
            />
            <StatCard
              label="Spending"
              value={formatCurrency(data.summary.totalSpending)}
              icon={ArrowUpFromLine}
              tone="purple"
              detail={`Outgoing transfers · ${changeLabel(data.summary.spendingChangePercent, data.summary.previousMonth)}`}
            />
            <StatCard
              label="Net amount"
              value={formatCurrency(data.summary.netAmount)}
              icon={data.summary.netAmount < 0 ? Minus : TrendingUp}
              tone="blue"
              detail={`Compared with ${monthLabel(data.summary.previousMonth)}`}
            />
            <StatCard
              label="Transactions"
              value={data.summary.transactionCount.toLocaleString("en-IN")}
              icon={Activity}
              tone="purple"
              detail={`Highest spend: ${highestCategory?.category ?? "None this month"}`}
            />
          </section>

          <section className="grid min-w-0 gap-5 xl:grid-cols-2">
            <article className="min-w-0 rounded-2xl border border-line bg-white shadow-sm">
              <header className="border-b border-line px-5 py-4 sm:px-6">
                <h2 className="font-semibold tracking-tight text-ink">
                  Category-wise spending
                </h2>
                <p className="mt-1 text-xs text-muted">
                  {monthLabel(data.categories.month)} · outgoing transfers only
                </p>
              </header>
              {data.categories.categories.length === 0 || categoryTotal === 0 ? (
                <div className="flex min-h-72 flex-col items-center justify-center px-6 text-center">
                  <p className="text-sm font-semibold text-ink">
                    No category spending for this month
                  </p>
                  <p className="mt-1 max-w-sm text-sm text-muted">
                    Completed outgoing transfers will appear here when recorded.
                  </p>
                </div>
              ) : (
                <div className="grid min-w-0 items-center gap-2 p-4 sm:grid-cols-[minmax(0,1fr)_minmax(150px,0.9fr)] sm:p-5">
                  <div className="h-64 min-w-0">
                    <ResponsiveContainer width="100%" height="100%">
                      <PieChart>
                        <Pie
                          data={data.categories.categories}
                          dataKey="amount"
                          nameKey="category"
                          innerRadius={62}
                          outerRadius={96}
                          paddingAngle={3}
                          stroke="none"
                        >
                          {data.categories.categories.map((category, index) => (
                            <Cell
                              key={category.category}
                              fill={chartColors[index % chartColors.length]}
                            />
                          ))}
                        </Pie>
                        <Tooltip
                          formatter={(value) =>
                            formatCurrency(Number(value))
                          }
                          contentStyle={{
                            borderRadius: "12px",
                            border: "1px solid #e6e9f1",
                            boxShadow: "0 8px 24px rgba(23, 33, 58, 0.08)",
                          }}
                        />
                      </PieChart>
                    </ResponsiveContainer>
                  </div>
                  <ul className="space-y-3 px-2 pb-2 sm:px-0">
                    {data.categories.categories.map((category, index) => {
                      const percentage = (category.amount / categoryTotal) * 100;
                      return (
                        <li
                          key={category.category}
                          className="flex items-start gap-2.5 text-xs"
                        >
                          <span
                            className="mt-0.5 size-2.5 shrink-0 rounded-full"
                            style={{
                              backgroundColor:
                                chartColors[index % chartColors.length],
                            }}
                          />
                          <span className="min-w-0 flex-1">
                            <span className="block truncate font-medium text-ink">
                              {category.category}
                            </span>
                            <span className="mt-0.5 block text-muted">
                              {formatCurrency(category.amount)} ·{" "}
                              {percentage.toFixed(1)}%
                            </span>
                          </span>
                        </li>
                      );
                    })}
                  </ul>
                </div>
              )}
            </article>

            <article className="min-w-0 rounded-2xl border border-line bg-white shadow-sm">
              <header className="border-b border-line px-5 py-4 sm:px-6">
                <h2 className="font-semibold tracking-tight text-ink">
                  Monthly trend
                </h2>
                <p className="mt-1 text-xs text-muted">
                  Income and spending · {monthLabel(data.trend.fromMonth)} to{" "}
                  {monthLabel(data.trend.throughMonth)}
                </p>
              </header>
              {!hasTrendData ? (
                <div className="flex min-h-72 flex-col items-center justify-center px-6 text-center">
                  <p className="text-sm font-semibold text-ink">
                    No trend data for this period
                  </p>
                  <p className="mt-1 max-w-sm text-sm text-muted">
                    Income and spending will appear after wallet activity is recorded.
                  </p>
                </div>
              ) : (
                <>
                  <div className="h-72 min-w-0 p-3 pr-5 pt-5 sm:p-5">
                    <ResponsiveContainer width="100%" height="100%">
                      <LineChart
                        data={data.trend.trend}
                        margin={{ top: 8, right: 8, left: 4, bottom: 4 }}
                      >
                        <CartesianGrid
                          stroke="#e9ebf2"
                          strokeDasharray="4 4"
                          vertical={false}
                        />
                        <XAxis
                          dataKey="month"
                          tickFormatter={monthLabel}
                          tick={{ fill: "#737b91", fontSize: 11 }}
                          axisLine={false}
                          tickLine={false}
                          minTickGap={8}
                        />
                        <YAxis
                          width={58}
                          tickFormatter={(value: number) =>
                            new Intl.NumberFormat("en-IN", {
                              notation: "compact",
                              style: "currency",
                              currency: "INR",
                              maximumFractionDigits: 1,
                            }).format(value)
                          }
                          tick={{ fill: "#737b91", fontSize: 10 }}
                          axisLine={false}
                          tickLine={false}
                        />
                        <Tooltip
                          labelFormatter={(label) => monthLabel(String(label))}
                          formatter={(value, name) => [
                            formatCurrency(Number(value)),
                            name === "Income" || name === "income"
                              ? "Income"
                              : "Spending",
                          ]}
                          contentStyle={{
                            borderRadius: "12px",
                            border: "1px solid #e6e9f1",
                            boxShadow: "0 8px 24px rgba(23, 33, 58, 0.08)",
                          }}
                        />
                        <Line
                          type="monotone"
                          dataKey="income"
                          name="Income"
                          stroke="#2c9b78"
                          strokeWidth={2.5}
                          dot={{ r: 3, fill: "#2c9b78" }}
                          activeDot={{ r: 5 }}
                        />
                        <Line
                          type="monotone"
                          dataKey="spending"
                          name="Spending"
                          stroke="#6b5ce7"
                          strokeWidth={2.5}
                          dot={{ r: 3, fill: "#6b5ce7" }}
                          activeDot={{ r: 5 }}
                        />
                      </LineChart>
                    </ResponsiveContainer>
                  </div>
                  <div className="flex justify-center gap-5 border-t border-line px-4 py-3 text-xs text-muted">
                    <span className="inline-flex items-center gap-2">
                      <span className="size-2 rounded-full bg-emerald-600" />
                      Income
                    </span>
                    <span className="inline-flex items-center gap-2">
                      <span className="size-2 rounded-full bg-purple" />
                      Spending
                    </span>
                  </div>
                </>
              )}
            </article>
          </section>
        </>
      ) : null}
    </main>
  );
}
