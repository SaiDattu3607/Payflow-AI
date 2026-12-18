import { api } from "./api";
import type {
  AnalyticsSummaryResponse,
  CategoryOptionResponse,
  CategorySpendingResponse,
  DepositRequest,
  MonthlyTrendResponse,
  TransactionHistoryResponse,
  TransactionPageResponse,
  TransactionQueryParams,
  TransactionResponse,
  TransferRequest,
  WalletResponse,
} from "../types/api";

export async function getWallet(signal?: AbortSignal) {
  const { data } = await api.get<WalletResponse>("/api/wallet", { signal });
  return data;
}

export async function getAnalyticsSummary(
  month: string,
  signal?: AbortSignal,
) {
  const { data } = await api.get<AnalyticsSummaryResponse>(
    "/api/analytics/summary",
    { params: { month }, signal },
  );
  return data;
}

export async function getCategorySpending(
  month: string,
  signal?: AbortSignal,
) {
  const { data } = await api.get<CategorySpendingResponse>(
    "/api/analytics/categories",
    { params: { month }, signal },
  );
  return data;
}

export async function getRecentTransactions(
  size: number,
  signal?: AbortSignal,
) {
  const { data } = await api.get<TransactionPageResponse>(
    "/api/transactions",
    { params: { page: 0, size }, signal },
  );
  return data;
}

export async function getTransactions(
  params: TransactionQueryParams,
  signal?: AbortSignal,
) {
  const { data } = await api.get<TransactionPageResponse>("/api/transactions", {
    params,
    signal,
  });
  return data;
}

export async function getTransaction(
  transactionId: string,
  signal?: AbortSignal,
) {
  const { data } = await api.get<TransactionHistoryResponse>(
    `/api/transactions/${transactionId}`,
    { signal },
  );
  return data;
}

export async function getTransactionCategories(signal?: AbortSignal) {
  const { data } = await api.get<CategoryOptionResponse[]>("/api/categories", {
    signal,
  });
  return data;
}

export async function exportTransactions(
  params: Omit<TransactionQueryParams, "page" | "size">,
  signal?: AbortSignal,
) {
  const { data } = await api.get<Blob>("/api/transactions/export", {
    params,
    responseType: "blob",
    signal,
  });
  return data;
}

export async function getMonthlyTrend(
  months: number,
  throughMonth: string,
  signal?: AbortSignal,
) {
  const { data } = await api.get<MonthlyTrendResponse>(
    "/api/analytics/monthly-trend",
    { params: { months, throughMonth }, signal },
  );
  return data;
}

export async function createDeposit(
  request: DepositRequest,
  idempotencyKey: string,
) {
  const { data } = await api.post<TransactionResponse>(
    "/api/wallet/deposits",
    request,
    { headers: { "Idempotency-Key": idempotencyKey } },
  );
  return data;
}

export async function createTransfer(
  request: TransferRequest,
  idempotencyKey: string,
) {
  const { data } = await api.post<TransactionResponse>(
    "/api/transfers",
    request,
    { headers: { "Idempotency-Key": idempotencyKey } },
  );
  return data;
}
