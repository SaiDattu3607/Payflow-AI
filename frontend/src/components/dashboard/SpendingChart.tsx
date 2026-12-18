import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from "recharts";
import type { CategorySpendingItem } from "../../types/api";
import { formatCurrency } from "../../utils/formatCurrency";

const chartColors = ["#6b5ce7", "#3779d8", "#2c9b78", "#e7a23b", "#d56a83"];

export function SpendingChart({
  categories,
  currency,
}: {
  categories: CategorySpendingItem[];
  currency: string;
}) {
  return (
    <section className="rounded-2xl border border-line bg-white shadow-sm">
      <header className="border-b border-line px-5 py-4 sm:px-6">
        <h2 className="font-semibold tracking-tight text-ink">
          Spending overview
        </h2>
        <p className="mt-1 text-xs text-muted">
          Spending by category this month
        </p>
      </header>

      {categories.length === 0 ? (
        <div className="flex min-h-64 flex-col items-center justify-center px-6 text-center">
          <p className="text-sm font-medium text-ink">No spending to chart yet</p>
          <p className="mt-1 text-sm text-muted">
            Completed outgoing transfers will appear here.
          </p>
        </div>
      ) : (
        <div className="grid items-center gap-2 p-4 sm:grid-cols-[minmax(0,1fr)_minmax(130px,0.8fr)] sm:gap-0 sm:p-5">
          <div className="h-56 min-w-0">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={categories}
                  dataKey="amount"
                  nameKey="category"
                  innerRadius={58}
                  outerRadius={88}
                  paddingAngle={3}
                  stroke="none"
                >
                  {categories.map((category, index) => (
                    <Cell
                      key={category.category}
                      fill={chartColors[index % chartColors.length]}
                    />
                  ))}
                </Pie>
                <Tooltip
                  formatter={(value) =>
                    formatCurrency(Number(value), currency)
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
            {categories.map((category, index) => (
              <li
                key={category.category}
                className="flex items-start gap-2.5 text-xs"
              >
                <span
                  className="mt-0.5 size-2.5 shrink-0 rounded-full"
                  style={{
                    backgroundColor: chartColors[index % chartColors.length],
                  }}
                />
                <span className="min-w-0 flex-1">
                  <span className="block truncate font-medium text-ink">
                    {category.category}
                  </span>
                  <span className="mt-0.5 block text-muted">
                    {formatCurrency(category.amount, currency)}
                  </span>
                </span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
