import { Navigate } from "react-router-dom";
import { RouteLoading } from "../components/common/RouteLoading";
import { useAuth } from "../context/AuthContext";

export function HomeRedirect() {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return <RouteLoading />;
  }

  return (
    <Navigate
      to={isAuthenticated ? "/dashboard" : "/login"}
      replace
    />
  );
}
