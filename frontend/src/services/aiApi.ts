import { api } from "./api";
import type { AiChatRequest, AiChatResponse, AiInsightResponse } from "../types/api";

export async function chatWithAi(request: AiChatRequest) {
  const { data } = await api.post<AiChatResponse>("/api/ai/chat", request, {
    timeout: 40_000,
  });
  return data;
}

export async function generateMonthlyInsight(month: string) {
  const { data } = await api.post<AiInsightResponse>(
    "/api/ai/insights/monthly",
    null,
    { params: { month }, timeout: 40_000 },
  );
  return data;
}

export async function getMonthlyInsights(month: string, signal?: AbortSignal) {
  const { data } = await api.get<AiInsightResponse[]>("/api/ai/insights", {
    params: { month },
    signal,
  });
  return data;
}
