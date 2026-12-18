import { lazy, Suspense } from "react";
import { createBrowserRouter, RouterProvider } from "react-router-dom";
import { AuthProvider } from "./context/AuthContext";
import { DashboardLayout } from "./layouts/DashboardLayout";
import { ProtectedRoute } from "./layouts/ProtectedRoute";
import { PublicOnlyRoute } from "./layouts/PublicOnlyRoute";
import { DashboardPage } from "./pages/DashboardPage";
import { LoginPage } from "./pages/LoginPage";
import { RegisterPage } from "./pages/RegisterPage";
import { HomeRedirect } from "./layouts/HomeRedirect";
import { WalletPage } from "./pages/WalletPage";

const TransactionsPage = lazy(() =>
  import("./pages/TransactionsPage").then(({ TransactionsPage }) => ({
    default: TransactionsPage,
  })),
);
const AnalyticsPage = lazy(() =>
  import("./pages/AnalyticsPage").then(({ AnalyticsPage }) => ({
    default: AnalyticsPage,
  })),
);
const AiPage = lazy(() =>
  import("./pages/AiPage").then(({ AiPage }) => ({
    default: AiPage,
  })),
);

const router = createBrowserRouter([
  {
    path: "/",
    element: <HomeRedirect />,
  },
  {
    element: <PublicOnlyRoute />,
    children: [
      { path: "/login", element: <LoginPage /> },
      { path: "/register", element: <RegisterPage /> },
    ],
  },
  {
    element: <ProtectedRoute />,
    children: [
      {
        element: <DashboardLayout />,
        children: [
          { path: "/dashboard", element: <DashboardPage /> },
          { path: "/wallet/*", element: <WalletPage /> },
          {
            path: "/transactions/*",
            element: (
              <Suspense fallback={<PageLoadingFallback />}>
                <TransactionsPage />
              </Suspense>
            ),
          },
          {
            path: "/analytics/*",
            element: (
              <Suspense fallback={<PageLoadingFallback />}>
                <AnalyticsPage />
              </Suspense>
            ),
          },
          {
            path: "/ai/*",
            element: (
              <Suspense fallback={<PageLoadingFallback />}>
                <AiPage />
              </Suspense>
            ),
          },
        ],
      },
    ],
  },
  {
    path: "*",
    element: <HomeRedirect />,
  },
]);

function PageLoadingFallback() {
  return (
    <main className="mx-auto max-w-7xl p-4 sm:p-6 lg:p-8">
      <div
        className="h-52 animate-pulse rounded-2xl bg-slate-200"
        role="status"
        aria-label="Loading page"
      />
    </main>
  );
}

export function App() {
  return (
    <AuthProvider>
      <RouterProvider router={router} />
    </AuthProvider>
  );
}
