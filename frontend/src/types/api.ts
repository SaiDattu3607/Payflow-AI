export interface ApiErrorResponse {
  timestamp: string;
  status: number;
  code: string;
  message: string;
  path: string;
}

export interface UserResponse {
  id: string;
  name: string;
  email: string;
  createdAt: string;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserResponse;
}

export interface WalletResponse {
  walletId: string;
  balance: number;
  currency: string;
  createdAt: string;
  updatedAt: string;
}

export interface DepositRequest {
  amount: string;
  description: string | null;
}

export interface TransferRequest {
  recipientEmail: string;
  amount: string;
  description: string | null;
}

export interface TransactionResponse {
  transactionId: string;
  type: TransactionType;
  sender: string | null;
  receiver: string;
  amount: number;
  status: TransactionStatus;
  description: string | null;
  createdAt: string;
}

export type TransactionType = "DEPOSIT" | "TRANSFER";
export type TransactionStatus = "PENDING" | "COMPLETED" | "FAILED";
export type TransactionDirection = "INCOMING" | "OUTGOING";

export interface TransactionPartyResponse {
  name: string;
  email: string;
}

export interface TransactionHistoryResponse {
  transactionId: string;
  amount: number;
  sender: TransactionPartyResponse | null;
  receiver: TransactionPartyResponse | null;
  direction: TransactionDirection;
  type: TransactionType;
  category: string | null;
  description: string | null;
  status: TransactionStatus;
  timestamp: string;
}

export interface TransactionPageResponse {
  content: TransactionHistoryResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface CategoryOptionResponse {
  id: number;
  name: string;
}

export interface TransactionQueryParams {
  page?: number;
  size?: number;
  search?: string;
  from?: string;
  to?: string;
  type?: TransactionType;
  status?: TransactionStatus;
  categoryId?: number;
}

export interface AnalyticsSummaryResponse {
  month: string;
  totalIncome: number;
  totalSpending: number;
  netAmount: number;
  transactionCount: number;
  previousMonth: string;
  previousIncome: number;
  previousSpending: number;
  previousNetAmount: number;
  previousTransactionCount: number;
  incomeChangePercent: number | null;
  spendingChangePercent: number | null;
  netChangePercent: number | null;
}

export interface CategorySpendingItem {
  category: string;
  amount: number;
}

export interface CategorySpendingResponse {
  month: string;
  categories: CategorySpendingItem[];
}

export interface MonthlyTrendItem {
  month: string;
  income: number;
  spending: number;
}

export interface MonthlyTrendResponse {
  months: number;
  fromMonth: string;
  throughMonth: string;
  trend: MonthlyTrendItem[];
}

export interface AiChatRequest {
  question: string;
  month: string;
}

export interface AiChatResponse {
  answer: string;
  generatedAt: string;
}

export interface AiInsightResponse {
  id: string;
  insight: string;
  insightType: "MONTHLY_SUMMARY" | "BUDGET_SUGGESTION" | "SPENDING_PATTERN" | "UNUSUAL_SPENDING";
  referenceMonth: string;
  createdAt: string;
}
