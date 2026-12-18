import {
  ArrowLeftRight,
  ChartNoAxesCombined,
  LayoutDashboard,
  LogOut,
  Menu,
  Sparkles,
  Wallet,
  X,
} from "lucide-react";
import { useEffect, useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { BrandMark } from "../components/common/BrandMark";
import { FinancialActionProvider } from "../context/FinancialActionContext";
import { useAuth } from "../context/AuthContext";

const navigation = [
  { label: "Overview", to: "/dashboard", Icon: LayoutDashboard },
  { label: "My Wallet", to: "/wallet", Icon: Wallet },
  { label: "Transactions", to: "/transactions", Icon: ArrowLeftRight },
  { label: "Analytics", to: "/analytics", Icon: ChartNoAxesCombined },
  { label: "AI Assistant", to: "/ai", Icon: Sparkles },
];

export function DashboardLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  useEffect(() => {
    setMobileMenuOpen(false);
  }, [location.pathname]);

  function handleLogout() {
    logout();
    navigate("/login", { replace: true });
  }

  const initials =
    user?.name
      .trim()
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part[0] ?? "")
      .join("")
      .toUpperCase() ?? "U";
  const currentPage =
    navigation.find(
      (item) =>
        location.pathname === item.to ||
        location.pathname.startsWith(`${item.to}/`),
    )?.label ?? "PayFlow AI";

  return (
    <FinancialActionProvider>
      <div className="flex min-h-screen bg-page text-ink">
        {mobileMenuOpen ? (
          <button
            type="button"
            className="fixed inset-0 z-40 bg-ink/35 lg:hidden"
            aria-label="Close navigation menu"
            onClick={() => setMobileMenuOpen(false)}
          />
        ) : null}

        <aside
          className={`fixed inset-y-0 left-0 z-50 flex h-screen w-64 -translate-x-full flex-col border-r border-line bg-white transition-transform duration-200 lg:sticky lg:z-auto lg:translate-x-0 ${
            mobileMenuOpen ? "translate-x-0" : ""
          }`}
          aria-label="Main navigation"
        >
          <div className="flex h-16 shrink-0 items-center justify-between border-b border-line px-5">
            <BrandMark />
            <button
              type="button"
              onClick={() => setMobileMenuOpen(false)}
              className="rounded-lg p-2 text-muted hover:bg-page hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple lg:hidden"
              aria-label="Close navigation menu"
            >
              <X aria-hidden="true" size={19} />
            </button>
          </div>

          <nav className="flex-1 space-y-1 px-3 py-6">
            <p className="px-3 pb-3 text-[11px] font-semibold uppercase tracking-[0.14em] text-slate-400">
              Workspace
            </p>
            {navigation.map(({ label, to, Icon }) => (
              <NavLink
                key={to}
                to={to}
                end={to === "/dashboard"}
                className={({ isActive }) =>
                  `flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple ${
                    isActive
                      ? "bg-purple/10 text-purple"
                      : "text-muted hover:bg-page hover:text-ink"
                  }`
                }
              >
                <Icon aria-hidden="true" size={19} strokeWidth={1.8} />
                {label}
              </NavLink>
            ))}
          </nav>

          <div className="border-t border-line p-4">
            <div className="flex items-center gap-3 rounded-xl px-2 py-3">
              <span className="flex size-10 shrink-0 items-center justify-center rounded-full bg-purple/10 text-sm font-semibold text-purple">
                {initials}
              </span>
              <span className="min-w-0">
                <span className="block truncate text-sm font-semibold text-ink">
                  {user?.name}
                </span>
                <span className="block truncate text-xs text-muted">
                  {user?.email}
                </span>
              </span>
            </div>
            <button
              type="button"
              onClick={handleLogout}
              className="mt-1 flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium text-muted hover:bg-page hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
            >
              <LogOut aria-hidden="true" size={18} />
              Sign out
            </button>
          </div>
        </aside>

        <div className="min-w-0 flex-1">
          <header className="sticky top-0 z-30 flex h-16 items-center justify-between border-b border-line bg-white/95 px-4 backdrop-blur sm:px-6 lg:px-8">
            <div className="flex min-w-0 items-center gap-3">
              <button
                type="button"
                onClick={() => setMobileMenuOpen(true)}
                className="rounded-lg p-2 text-muted hover:bg-page hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple lg:hidden"
                aria-label="Open navigation menu"
                aria-expanded={mobileMenuOpen}
              >
                <Menu aria-hidden="true" size={20} />
              </button>
              <p className="truncate text-sm font-semibold text-ink sm:text-base">
                {currentPage}
              </p>
            </div>
            <div className="flex items-center gap-3">
              <span className="hidden text-right sm:block">
                <span className="block text-sm font-medium text-ink">
                  {user?.name}
                </span>
                <span className="block text-xs text-muted">
                  INR simulated wallet
                </span>
              </span>
              <span className="flex size-9 items-center justify-center rounded-full bg-blue/10 text-xs font-semibold text-blue sm:hidden">
                {initials}
              </span>
            </div>
          </header>

          <Outlet />
        </div>
      </div>
    </FinancialActionProvider>
  );
}
