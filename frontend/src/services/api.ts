import axios, { type AxiosError } from "axios";
import { authToken } from "../utils/authToken";
import type { ApiErrorResponse } from "../types/api";

const configuredApiBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();

if (!configuredApiBaseUrl) {
  throw new Error("VITE_API_BASE_URL must be configured before starting the app.");
}

const apiBaseUrl = configuredApiBaseUrl.replace(/\/+$/, "");

export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status?: number,
    public readonly code?: string,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

export const api = axios.create({
  baseURL: apiBaseUrl,
  timeout: 15_000,
  headers: {
    "Content-Type": "application/json",
  },
});

api.interceptors.request.use((config) => {
  const token = authToken.get();

  if (token) {
    config.headers.set("Authorization", `Bearer ${token}`);
  }

  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error);
    }

    if (!axios.isAxiosError<ApiErrorResponse>(error)) {
      return Promise.reject(error);
    }

    const axiosError: AxiosError<ApiErrorResponse> = error;
    const response = axiosError.response;

    if (response?.status === 401) {
      const hadToken = authToken.get() !== null;
      authToken.clear();

      if (hadToken && typeof window !== "undefined") {
        window.dispatchEvent(new Event("payflow:unauthorized"));
      }
    }

    return Promise.reject(
      new ApiError(
        response?.data?.message ?? "The request could not be completed.",
        response?.data?.status ?? response?.status,
        response?.data?.code,
      ),
    );
  },
);
