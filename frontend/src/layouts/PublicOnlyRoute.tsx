import { Navigate, Outlet } from "react-router-dom";
import { RouteLoading } from "../components/common/RouteLoading";
import { useAuth } from "../context/AuthContext";

export function PublicOnlyRoute() {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return <RouteLoading />;
  }

  return isAuthenticated ? <Navigate to="/dashboard" replace /> : <Outlet />;
}
