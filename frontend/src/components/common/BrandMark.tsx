import { WalletCards } from "lucide-react";
import { Link } from "react-router-dom";

export function BrandMark() {
  return (
    <Link
      to="/"
      aria-label="PayFlow AI home"
      className="inline-flex items-center gap-3"
    >
      <span className="flex size-10 items-center justify-center rounded-xl bg-purple text-white shadow-sm">
        <WalletCards aria-hidden="true" size={21} strokeWidth={1.9} />
      </span>
      <span className="text-lg font-semibold tracking-tight text-ink">
        PayFlow <span className="text-purple">AI</span>
      </span>
    </Link>
  );
}
