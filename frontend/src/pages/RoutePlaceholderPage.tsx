import { Link } from "react-router-dom";
import { BrandMark } from "../components/common/BrandMark";

export function RoutePlaceholderPage({ title }: { title: string }) {
  return (
    <div className="min-h-screen bg-page text-ink">
      <header className="border-b border-line bg-white">
        <div className="mx-auto flex h-16 max-w-6xl items-center px-5 sm:px-8">
          <BrandMark />
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-5 py-12 sm:px-8">
        <h1 className="text-2xl font-semibold tracking-tight">{title}</h1>
        <p className="mt-3 text-sm leading-6 text-muted">
          This protected area will be implemented in a later stage.
        </p>
        <Link
          to="/dashboard"
          className="mt-6 inline-flex rounded-lg font-medium text-purple hover:text-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
        >
          Back to dashboard
        </Link>
      </main>
    </div>
  );
}
