import { LogOut } from "lucide-react";
import { useNavigate } from "react-router-dom";
import { BrandMark } from "../components/common/BrandMark";
import { useAuth } from "../context/AuthContext";

export function DashboardPage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    navigate("/login", { replace: true });
  }

  return (
    <div className="min-h-screen bg-page text-ink">
      <header className="border-b border-line bg-white">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-5 sm:px-8">
          <BrandMark />
          <button
            type="button"
            onClick={handleLogout}
            className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm font-medium text-muted hover:bg-page hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
          >
            <LogOut aria-hidden="true" size={17} />
            Sign out
          </button>
        </div>
      </header>

      <main className="mx-auto max-w-6xl px-5 py-12 sm:px-8 sm:py-16">
        <section className="rounded-3xl border border-line bg-white p-7 shadow-[0_12px_40px_rgba(23,33,58,0.05)] sm:p-10">
          <p className="text-sm font-medium text-purple">Account access</p>
          <h1 className="mt-3 text-3xl font-semibold tracking-tight">
            Welcome, {user?.name}
          </h1>
          <p className="mt-3 max-w-xl text-sm leading-6 text-muted">
            You’re signed in to PayFlow AI. Your wallet and financial
            dashboard features will be added in their upcoming stages.
          </p>
        </section>
      </main>
    </div>
  );
}
