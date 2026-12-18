import { useEffect, useState } from "react";
import type {
  AnalyticsSummaryResponse,
  CategorySpendingResponse,
  TransactionPageResponse,
  WalletResponse,
} from "../types/api";
import { currentMonth } from "../utils/currentMonth";
import { apiErrorMessage } from "../utils/apiErrorMessage";
import {
  getAnalyticsSummary,
  getCategorySpending,
  getRecentTransactions,
  getWallet,
} from "../services/financialApi";
import { useFinancialRefreshVersion } from "./useFinancialRefreshVersion";

export interface DashboardData {
  wallet: WalletResponse;
  summary: AnalyticsSummaryResponse;
  recentTransactions: TransactionPageResponse;
  categories: CategorySpendingResponse;
}

export function useDashboardData() {
  const month = currentMonth();
  const refreshVersion = useFinancialRefreshVersion();
  const [data, setData] = useState<DashboardData | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    setIsLoading(true);
    setError(null);

    Promise.all([
      getWallet(controller.signal),
      getAnalyticsSummary(month, controller.signal),
      getRecentTransactions(5, controller.signal),
      getCategorySpending(month, controller.signal),
    ])
      .then(([wallet, summary, recentTransactions, categories]) => {
        if (active) {
          setData({ wallet, summary, recentTransactions, categories });
        }
      })
      .catch((requestError: unknown) => {
        if (active && !controller.signal.aborted) {
          setError(apiErrorMessage(requestError));
        }
      })
      .finally(() => {
        if (active) {
          setIsLoading(false);
        }
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [month, refreshVersion, retryVersion]);

  return {
    data,
    isLoading,
    error,
    retry: () => setRetryVersion((current) => current + 1),
  };
}
