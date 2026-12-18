import { createBrowserRouter, RouterProvider } from "react-router-dom";
import { AuthProvider } from "./context/AuthContext";
import { ProtectedRoute } from "./layouts/ProtectedRoute";
import { PublicOnlyRoute } from "./layouts/PublicOnlyRoute";
import { DashboardPage } from "./pages/DashboardPage";
import { LoginPage } from "./pages/LoginPage";
import { RegisterPage } from "./pages/RegisterPage";
import { RoutePlaceholderPage } from "./pages/RoutePlaceholderPage";
import { HomeRedirect } from "./layouts/HomeRedirect";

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
      { path: "/dashboard", element: <DashboardPage /> },
      {
        path: "/wallet/*",
        element: <RoutePlaceholderPage title="Wallet" />,
      },
      {
        path: "/transactions/*",
        element: <RoutePlaceholderPage title="Transactions" />,
      },
      {
        path: "/analytics/*",
        element: <RoutePlaceholderPage title="Analytics" />,
      },
      { path: "/ai/*", element: <RoutePlaceholderPage title="AI assistant" /> },
    ],
  },
  {
    path: "*",
    element: <HomeRedirect />,
  },
]);

export function App() {
  return (
    <AuthProvider>
      <RouterProvider router={router} />
    </AuthProvider>
  );
}
