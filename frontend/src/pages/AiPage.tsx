import {
  AlertCircle,
  CalendarDays,
  Lightbulb,
  LoaderCircle,
  Send,
  Sparkles,
} from "lucide-react";
import { useEffect, useState, type FormEvent } from "react";
import type { AiInsightResponse } from "../types/api";
import { ApiError } from "../services/api";
import {
  chatWithAi,
  generateMonthlyInsight,
  getMonthlyInsights,
} from "../services/aiApi";
import { apiErrorMessage } from "../utils/apiErrorMessage";
import { currentMonth } from "../utils/currentMonth";

interface ConversationEntry {
  id: string;
  question: string;
  answer: string;
  month: string;
}

const suggestedQuestions = [
  "Where did I spend the most this month?",
  "Compare this month with last month.",
  "Suggest practical ways I could save.",
];

function aiErrorMessage(error: unknown) {
  if (error instanceof ApiError) {
    if (error.status === undefined) {
      return "The AI assistant could not connect or took too long to respond. Please try again.";
    }
    if (error.code === "AI_NOT_CONFIGURED") {
      return "The AI assistant has not been configured by the server yet.";
    }
    if (error.code === "AI_RATE_LIMITED") {
      return "The AI assistant is busy. Please wait a moment and try again.";
    }
    if (error.code === "AI_UNAVAILABLE") {
      return "The AI assistant is temporarily unavailable. Your wallet and financial data are unaffected.";
    }
    if (error.code === "AI_INVALID_RESPONSE") {
      return "The AI assistant could not prepare a reliable response. Please try again.";
    }
    return error.message;
  }
  return apiErrorMessage(error);
}

function formatInsightDate(value: string) {
  return new Intl.DateTimeFormat("en-IN", {
    dateStyle: "medium",
    timeZone: "UTC",
  }).format(new Date(value));
}

export function AiPage() {
  const [month, setMonth] = useState(currentMonth);
  const [question, setQuestion] = useState("");
  const [conversation, setConversation] = useState<ConversationEntry[]>([]);
  const [insights, setInsights] = useState<AiInsightResponse[]>([]);
  const [isSending, setIsSending] = useState(false);
  const [isLoadingInsights, setIsLoadingInsights] = useState(true);
  const [isGeneratingInsight, setIsGeneratingInsight] = useState(false);
  const [chatError, setChatError] = useState<string | null>(null);
  const [insightError, setInsightError] = useState<string | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;
    setInsights([]);
    setIsLoadingInsights(true);
    setInsightError(null);

    getMonthlyInsights(month, controller.signal)
      .then((response) => {
        if (active) setInsights(response);
      })
      .catch((error: unknown) => {
        if (active && !controller.signal.aborted) {
          setInsightError(aiErrorMessage(error));
        }
      })
      .finally(() => {
        if (active) setIsLoadingInsights(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [month]);

  async function sendQuestion(value: string) {
    const trimmedQuestion = value.trim();
    if (!trimmedQuestion || isSending) return;

    setChatError(null);
    setIsSending(true);
    try {
      const response = await chatWithAi({ question: trimmedQuestion, month });
      setConversation((entries) => [
        ...entries,
        {
          id: crypto.randomUUID(),
          question: trimmedQuestion,
          answer: response.answer,
          month,
        },
      ]);
      setQuestion("");
    } catch (error) {
      setChatError(aiErrorMessage(error));
    } finally {
      setIsSending(false);
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void sendQuestion(question);
  }

  async function handleGenerateInsight() {
    setInsightError(null);
    setIsGeneratingInsight(true);
    try {
      const insight = await generateMonthlyInsight(month);
      setInsights((current) => [insight, ...current]);
    } catch (error) {
      setInsightError(aiErrorMessage(error));
    } finally {
      setIsGeneratingInsight(false);
    }
  }

  return (
    <main className="mx-auto max-w-7xl space-y-6 p-4 sm:p-6 lg:p-8">
      <section className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <div className="mb-2 inline-flex items-center gap-2 rounded-full bg-purple/10 px-3 py-1 text-xs font-semibold text-purple">
            <Sparkles aria-hidden="true" size={14} />
            Private, read-only financial assistant
          </div>
          <h1 className="text-2xl font-semibold tracking-tight text-ink sm:text-3xl">
            Understand your money
          </h1>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-muted">
            Ask about your spending using figures calculated from your PayFlow
            transactions. Suggestions are educational, not financial advice.
          </p>
        </div>
        <label className="flex w-full flex-col gap-2 text-sm font-medium text-ink sm:w-auto">
          Month
          <span className="relative">
            <CalendarDays
              aria-hidden="true"
              size={17}
              className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted"
            />
            <input
              aria-label="Select month for AI analysis"
              type="month"
              value={month}
              onChange={(event) => setMonth(event.target.value)}
              className="rounded-xl border border-line bg-white py-2.5 pl-10 pr-3 text-sm text-ink outline-none focus:border-purple focus:ring-4 focus:ring-purple/10"
            />
          </span>
        </label>
      </section>

      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1.35fr)_minmax(18rem,0.65fr)]">
        <section className="overflow-hidden rounded-2xl border border-line bg-white shadow-sm">
          <div className="flex items-center gap-3 border-b border-line px-5 py-4 sm:px-6">
            <span className="flex size-10 items-center justify-center rounded-xl bg-purple/10 text-purple">
              <Sparkles aria-hidden="true" size={19} />
            </span>
            <div>
              <h2 className="font-semibold text-ink">Ask PayFlow AI</h2>
              <p className="mt-0.5 text-xs text-muted">
                Answers use backend-calculated data for {month}.
              </p>
            </div>
          </div>

          <div className="min-h-72 space-y-5 px-5 py-5 sm:px-6">
            {conversation.length === 0 && !isSending ? (
              <div className="flex min-h-60 flex-col items-center justify-center text-center">
                <span className="flex size-12 items-center justify-center rounded-2xl bg-page text-purple">
                  <Lightbulb aria-hidden="true" size={22} />
                </span>
                <p className="mt-4 text-sm font-semibold text-ink">
                  What would you like to understand?
                </p>
                <p className="mt-1 max-w-sm text-xs leading-5 text-muted">
                  Your balance and transactions stay unchanged. Each answer
                  uses only your own financial summary.
                </p>
                <div className="mt-5 flex flex-wrap justify-center gap-2">
                  {suggestedQuestions.map((suggestion) => (
                    <button
                      key={suggestion}
                      type="button"
                      onClick={() => void sendQuestion(suggestion)}
                      disabled={isSending}
                      className="rounded-full border border-line px-3 py-2 text-xs font-medium text-muted transition-colors hover:border-purple/40 hover:bg-purple/5 hover:text-purple disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      {suggestion}
                    </button>
                  ))}
                </div>
              </div>
            ) : null}

            {conversation.map((entry) => (
              <article key={entry.id} className="space-y-3">
                <div className="ml-auto max-w-[90%] rounded-2xl rounded-br-md bg-purple px-4 py-3 text-sm leading-6 text-white">
                  <p>{entry.question}</p>
                  <p className="mt-1 text-[11px] text-white/75">{entry.month}</p>
                </div>
                <div className="max-w-[95%] rounded-2xl rounded-bl-md bg-page px-4 py-3 text-sm leading-6 text-ink">
                  <p className="whitespace-pre-wrap">{entry.answer}</p>
                  <p className="mt-2 text-[11px] text-muted">
                    PayFlow AI · {entry.month}
                  </p>
                </div>
              </article>
            ))}

            {isSending ? (
              <div
                className="flex items-center gap-2 rounded-xl bg-page px-4 py-3 text-sm text-muted"
                role="status"
              >
                <LoaderCircle aria-hidden="true" size={16} className="animate-spin" />
                Reviewing your financial context…
              </div>
            ) : null}

            {chatError ? (
              <p
                role="alert"
                className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm leading-5 text-red-700"
              >
                <AlertCircle aria-hidden="true" size={17} className="mt-0.5 shrink-0" />
                {chatError}
              </p>
            ) : null}
          </div>

          <form onSubmit={handleSubmit} className="border-t border-line p-4 sm:p-5">
            <label htmlFor="ai-question" className="sr-only">
              Ask a question about your finances
            </label>
            <div className="flex items-end gap-3 rounded-2xl border border-line bg-white p-2 focus-within:border-purple focus-within:ring-4 focus-within:ring-purple/10">
              <textarea
                id="ai-question"
                value={question}
                onChange={(event) => setQuestion(event.target.value)}
                maxLength={2000}
                rows={2}
                placeholder="Ask about your spending, trends, or ways to save…"
                className="max-h-40 min-h-12 flex-1 resize-y bg-transparent px-2 py-2 text-sm leading-6 text-ink outline-none placeholder:text-slate-400"
              />
              <button
                type="submit"
                disabled={!question.trim() || isSending}
                className="mb-0.5 inline-flex size-10 shrink-0 items-center justify-center rounded-xl bg-purple text-white transition-colors hover:bg-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple disabled:cursor-not-allowed disabled:bg-slate-300"
                aria-label="Send question"
              >
                {isSending ? (
                  <LoaderCircle aria-hidden="true" size={18} className="animate-spin" />
                ) : (
                  <Send aria-hidden="true" size={18} />
                )}
              </button>
            </div>
            <p className="mt-2 text-right text-[11px] text-muted">
              {question.length}/2000
            </p>
          </form>
        </section>

        <aside className="space-y-6">
          <section className="rounded-2xl border border-line bg-white p-5 shadow-sm sm:p-6">
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="flex size-10 items-center justify-center rounded-xl bg-blue/10 text-blue">
                  <Lightbulb aria-hidden="true" size={19} />
                </span>
                <h2 className="mt-4 font-semibold text-ink">Monthly summary</h2>
                <p className="mt-1 text-xs leading-5 text-muted">
                  Generate and save an AI explanation for {month}.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => void handleGenerateInsight()}
              disabled={isGeneratingInsight}
              className="mt-5 inline-flex w-full items-center justify-center gap-2 rounded-xl bg-ink px-4 py-3 text-sm font-semibold text-white transition-colors hover:bg-slate-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ink disabled:cursor-not-allowed disabled:opacity-60"
            >
              {isGeneratingInsight ? (
                <LoaderCircle aria-hidden="true" size={17} className="animate-spin" />
              ) : (
                <Sparkles aria-hidden="true" size={17} />
              )}
              {isGeneratingInsight ? "Generating summary…" : "Generate monthly summary"}
            </button>

            {insightError ? (
              <p role="alert" className="mt-3 text-sm leading-5 text-red-600">
                {insightError}
              </p>
            ) : null}

            <div className="mt-5 border-t border-line pt-5">
              <h3 className="text-xs font-semibold uppercase tracking-wide text-muted">
                Saved summaries
              </h3>
              {isLoadingInsights ? (
                <div className="mt-4 space-y-3" role="status" aria-label="Loading saved summaries">
                  <div className="h-16 animate-pulse rounded-xl bg-page" />
                  <div className="h-16 animate-pulse rounded-xl bg-page" />
                </div>
              ) : insights.length ? (
                <div className="mt-3 space-y-3">
                  {insights.map((insight) => (
                    <article
                      key={insight.id}
                      className="rounded-xl border border-line bg-page/70 p-4"
                    >
                      <p className="text-[11px] font-medium text-muted">
                        Saved {formatInsightDate(insight.createdAt)}
                      </p>
                      <p className="mt-2 whitespace-pre-wrap text-sm leading-6 text-ink">
                        {insight.insight}
                      </p>
                    </article>
                  ))}
                </div>
              ) : (
                <p className="mt-3 rounded-xl bg-page px-4 py-3 text-sm leading-5 text-muted">
                  No saved summary for this month yet.
                </p>
              )}
            </div>
          </section>

          <section className="rounded-2xl border border-blue/15 bg-blue/5 p-5 text-sm leading-6 text-muted">
            <h2 className="font-semibold text-ink">Your data stays private</h2>
            <p className="mt-2">
              PayFlow sends a minimized, backend-calculated summary and your
              question to Gemini. Account identifiers and transaction
              descriptions are excluded; email addresses and recognizable
              credentials in your question are redacted.
            </p>
          </section>
        </aside>
      </div>
    </main>
  );
}
