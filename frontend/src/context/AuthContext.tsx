import axios from "axios";
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { api, ApiError } from "../services/api";
import type {
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  UserResponse,
} from "../types/api";
import { authToken } from "../utils/authToken";

interface AuthContextValue {
  user: UserResponse | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  sessionError: string | null;
  login: (request: LoginRequest) => Promise<void>;
  register: (request: RegisterRequest) => Promise<UserResponse>;
  logout: () => void;
  clearSessionError: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [sessionError, setSessionError] = useState<string | null>(null);

  useEffect(() => {
    const handleUnauthorized = () => {
      setUser(null);
      setIsLoading(false);
      setSessionError("Your session has expired. Please sign in again.");
    };

    window.addEventListener("payflow:unauthorized", handleUnauthorized);

    const controller = new AbortController();
    const token = authToken.get();

    if (!token) {
      setIsLoading(false);
      return () => {
        controller.abort();
        window.removeEventListener("payflow:unauthorized", handleUnauthorized);
      };
    }

    api
      .get<UserResponse>("/api/users/me", { signal: controller.signal })
      .then(({ data }) => {
        if (!controller.signal.aborted) {
          setUser(data);
          setSessionError(null);
          setIsLoading(false);
        }
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted || axios.isCancel(error)) {
          return;
        }

        setUser(null);
        setIsLoading(false);

        if (error instanceof ApiError && error.status === 401) {
          authToken.clear();
          setSessionError("Your session has expired. Please sign in again.");
          return;
        }

        setSessionError(
          "We couldn't verify your session. Check your connection and try again.",
        );
      });

    return () => {
      controller.abort();
      window.removeEventListener("payflow:unauthorized", handleUnauthorized);
    };
  }, []);

  const login = useCallback(async (request: LoginRequest) => {
    const { data } = await api.post<LoginResponse>("/api/auth/login", request);

    if (!data.accessToken || !data.user?.id) {
      throw new ApiError("The server returned an invalid sign-in response.");
    }

    authToken.set(data.accessToken);
    setUser(data.user);
    setSessionError(null);
    setIsLoading(false);
  }, []);

  const register = useCallback(async (request: RegisterRequest) => {
    setSessionError(null);
    const { data } = await api.post<UserResponse>(
      "/api/auth/register",
      request,
    );
    return data;
  }, []);

  const logout = useCallback(() => {
    authToken.clear();
    setUser(null);
    setSessionError(null);
    setIsLoading(false);
  }, []);

  const clearSessionError = useCallback(() => {
    setSessionError(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: user !== null,
      isLoading,
      sessionError,
      login,
      register,
      logout,
      clearSessionError,
    }),
    [
      user,
      isLoading,
      sessionError,
      login,
      register,
      logout,
      clearSessionError,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error("useAuth must be used within an AuthProvider.");
  }

  return context;
}
