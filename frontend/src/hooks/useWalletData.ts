import { useEffect, useState } from "react";
import type { TransactionPageResponse, WalletResponse } from "../types/api";
import { getRecentTransactions, getWallet } from "../services/financialApi";
import { apiErrorMessage } from "../utils/apiErrorMessage";
import { useFinancialRefreshVersion } from "./useFinancialRefreshVersion";

export interface WalletPageData {
  wallet: WalletResponse;
  recentTransactions: TransactionPageResponse;
}

export function useWalletData() {
  const refreshVersion = useFinancialRefreshVersion();
  const [data, setData] = useState<WalletPageData | null>(null);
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
      getRecentTransactions(10, controller.signal),
    ])
      .then(([wallet, recentTransactions]) => {
        if (active) {
          setData({ wallet, recentTransactions });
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
  }, [refreshVersion, retryVersion]);

  return {
    data,
    isLoading,
    error,
    retry: () => setRetryVersion((current) => current + 1),
  };
}
