import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";

interface StatCardProps {
  label: string;
  value: string;
  icon: LucideIcon;
  tone: "purple" | "green" | "blue";
  detail?: ReactNode;
}

const toneClasses = {
  purple: "bg-purple/10 text-purple",
  green: "bg-emerald-50 text-emerald-700",
  blue: "bg-blue/10 text-blue",
};

export function StatCard({
  label,
  value,
  icon: Icon,
  tone,
  detail,
}: StatCardProps) {
  return (
    <section className="rounded-2xl border border-line bg-white p-5 shadow-sm sm:p-6">
      <div className="flex items-center justify-between gap-3">
        <p className="text-sm font-medium text-muted">{label}</p>
        <span
          className={`flex size-10 items-center justify-center rounded-xl ${toneClasses[tone]}`}
        >
          <Icon aria-hidden="true" size={19} />
        </span>
      </div>
      <p className="mt-5 text-2xl font-semibold tracking-tight text-ink">
        {value}
      </p>
      {detail ? <div className="mt-2 text-xs text-muted">{detail}</div> : null}
    </section>
  );
}
