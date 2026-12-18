import { CheckCircle2, X } from "lucide-react";
import {
  useEffect,
  useRef,
  useState,
  type FormEvent,
  type MouseEvent,
} from "react";
import { TextField } from "../common/TextField";
import { useAuth } from "../../context/AuthContext";
import type { TransactionResponse } from "../../types/api";
import { createDeposit, createTransfer } from "../../services/financialApi";
import { financialErrorMessage } from "../../utils/financialErrors";
import { formatCurrency } from "../../utils/formatCurrency";
import { notifyFinancialDataUpdated } from "../../utils/financialRefresh";

export type FinancialAction = "deposit" | "transfer";

interface FinancialActionDialogProps {
  action: FinancialAction;
  open: boolean;
  onClose: () => void;
}

const AMOUNT_PATTERN = /^\d{1,17}(?:\.\d{1,2})?$/;

function canonicalAmount(value: string) {
  const [whole, fraction = ""] = value.split(".");
  const normalizedWhole = whole.replace(/^0+(?=\d)/, "");
  const normalizedFraction = fraction.replace(/0+$/, "");

  return normalizedFraction
    ? `${normalizedWhole}.${normalizedFraction}`
    : normalizedWhole;
}

function getAmountError(value: string) {
  const normalized = value.trim();

  if (!AMOUNT_PATTERN.test(normalized)) {
    return "Enter an amount with no more than two decimal places.";
  }

  if (!/[1-9]/.test(normalized)) {
    return "Amount must be greater than zero.";
  }

  return "";
}

export function FinancialActionDialog({
  action,
  open,
  onClose,
}: FinancialActionDialogProps) {
  const { user } = useAuth();
  const [amount, setAmount] = useState("");
  const [description, setDescription] = useState("");
  const [recipientEmail, setRecipientEmail] = useState("");
  const [amountError, setAmountError] = useState("");
  const [recipientError, setRecipientError] = useState("");
  const [descriptionError, setDescriptionError] = useState("");
  const [formError, setFormError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [success, setSuccess] = useState<TransactionResponse | null>(null);
  const requestKey = useRef<{ fingerprint: string; key: string } | null>(null);
  const resetAfterSuccess = useRef(false);
  const previousOpen = useRef(false);
  const previousAction = useRef<FinancialAction | null>(null);

  useEffect(() => {
    if (!open) {
      previousOpen.current = false;
      return;
    }

    if (
      (previousAction.current !== null && previousAction.current !== action) ||
      (!previousOpen.current && resetAfterSuccess.current)
    ) {
      setAmount("");
      setDescription("");
      setRecipientEmail("");
      setAmountError("");
      setRecipientError("");
      setDescriptionError("");
      setFormError("");
      setSuccess(null);
      requestKey.current = null;
      resetAfterSuccess.current = false;
    }

    previousOpen.current = true;
    previousAction.current = action;
  }, [action, open]);

  useEffect(() => {
    if (!open) {
      return;
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape" && !isSubmitting) {
        onClose();
      }
    }

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [isSubmitting, onClose, open]);

  if (!open) {
    return null;
  }

  function closeFromBackdrop(event: MouseEvent<HTMLDivElement>) {
    if (event.target === event.currentTarget && !isSubmitting) {
      onClose();
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError("");

    const normalizedAmount = canonicalAmount(amount.trim());
    const nextAmountError = getAmountError(amount);
    const normalizedDescription = description.trim() || null;
    let isValid = true;

    setAmountError(nextAmountError);
    if (nextAmountError) {
      isValid = false;
    }

    if (normalizedDescription && normalizedDescription.length > 500) {
      setDescriptionError("Description must be 500 characters or fewer.");
      isValid = false;
    } else {
      setDescriptionError("");
    }

    const normalizedRecipient = recipientEmail.trim().toLowerCase();
    if (action === "transfer") {
      if (
        !normalizedRecipient ||
        normalizedRecipient.length > 320 ||
        !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedRecipient)
      ) {
        setRecipientError("Enter a valid recipient email address.");
        isValid = false;
      } else if (normalizedRecipient === user?.email.toLowerCase()) {
        setRecipientError("You cannot transfer money to your own account.");
        isValid = false;
      } else {
        setRecipientError("");
      }
    }

    if (!isValid) {
      return;
    }

    const fingerprint = JSON.stringify([
      action,
      action === "transfer" ? normalizedRecipient : null,
      normalizedAmount,
      normalizedDescription,
    ]);

    if (!requestKey.current || requestKey.current.fingerprint !== fingerprint) {
      requestKey.current = {
        fingerprint,
        key: crypto.randomUUID(),
      };
    }

    setIsSubmitting(true);

    try {
      const result =
        action === "deposit"
          ? await createDeposit(
              {
                amount: normalizedAmount,
                description: normalizedDescription,
              },
              requestKey.current.key,
            )
          : await createTransfer(
              {
                recipientEmail: normalizedRecipient,
                amount: normalizedAmount,
                description: normalizedDescription,
              },
              requestKey.current.key,
            );

      requestKey.current = null;
      resetAfterSuccess.current = true;
      setSuccess(result);
      notifyFinancialDataUpdated();
    } catch (error: unknown) {
      setFormError(financialErrorMessage(error));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div
      className="fixed inset-0 z-[60] flex items-center justify-center bg-ink/40 p-4 backdrop-blur-[2px]"
      onMouseDown={closeFromBackdrop}
    >
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="financial-action-title"
        className="w-full max-w-md rounded-2xl border border-line bg-white p-6 shadow-2xl sm:p-7"
      >
        {success ? (
          <div className="py-2 text-center" role="status" aria-live="polite">
            <span className="mx-auto flex size-14 items-center justify-center rounded-full bg-emerald-50 text-emerald-700">
              <CheckCircle2 aria-hidden="true" size={28} />
            </span>
            <h2
              id="financial-action-title"
              className="mt-5 text-xl font-semibold text-ink"
            >
              {action === "deposit" ? "Deposit complete" : "Transfer complete"}
            </h2>
            <p className="mt-2 text-sm leading-6 text-muted">
              {action === "deposit"
                ? `${formatCurrency(success.amount)} was added to your simulated wallet.`
                : `${formatCurrency(success.amount)} was sent to ${success.receiver}.`}
            </p>
            {success.description ? (
              <p className="mt-2 text-xs text-muted">{success.description}</p>
            ) : null}
            <button
              type="button"
              onClick={onClose}
              className="mt-7 w-full rounded-xl bg-purple px-4 py-3 text-sm font-semibold text-white hover:bg-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
            >
              Done
            </button>
          </div>
        ) : (
          <>
            <header className="flex items-start justify-between gap-4">
              <div>
                <p className="text-sm font-medium text-purple">
                  {action === "deposit" ? "Add simulated funds" : "Send money"}
                </p>
                <h2
                  id="financial-action-title"
                  className="mt-1 text-xl font-semibold tracking-tight text-ink"
                >
                  {action === "deposit" ? "Make a deposit" : "Transfer funds"}
                </h2>
              </div>
              <button
                type="button"
                onClick={onClose}
                disabled={isSubmitting}
                className="rounded-lg p-2 text-muted hover:bg-page hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple disabled:opacity-50"
                aria-label="Close"
              >
                <X aria-hidden="true" size={19} />
              </button>
            </header>

            {formError ? (
              <div
                className="mt-5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm leading-6 text-red-700"
                role="alert"
              >
                {formError}
              </div>
            ) : null}

            <form className="mt-6 space-y-5" onSubmit={handleSubmit} noValidate>
              {action === "transfer" ? (
                <TextField
                  id="transfer-recipient-email"
                  label="Recipient email"
                  type="email"
                  autoComplete="email"
                  placeholder="recipient@example.com"
                  value={recipientEmail}
                  onChange={(event) => {
                    setRecipientEmail(event.target.value);
                    setRecipientError("");
                    setFormError("");
                  }}
                  error={recipientError}
                  required
                />
              ) : null}

              <TextField
                id={`${action}-amount`}
                label="Amount (INR)"
                type="text"
                inputMode="decimal"
                placeholder="0.00"
                value={amount}
                onChange={(event) => {
                  setAmount(event.target.value);
                  setAmountError("");
                  setFormError("");
                }}
                error={amountError}
                required
              />

              <div>
                <label
                  htmlFor={`${action}-description`}
                  className="mb-2 block text-sm font-medium text-ink"
                >
                  Description <span className="font-normal text-muted">(optional)</span>
                </label>
                <textarea
                  id={`${action}-description`}
                  rows={3}
                  maxLength={500}
                  value={description}
                  onChange={(event) => {
                    setDescription(event.target.value);
                    setDescriptionError("");
                    setFormError("");
                  }}
                  placeholder={
                    action === "deposit"
                      ? "e.g. Monthly demo funds"
                      : "e.g. Dinner"
                  }
                  className={`block w-full resize-y rounded-xl border bg-white px-4 py-3 text-sm text-ink outline-none placeholder:text-slate-400 focus:border-purple focus:ring-4 focus:ring-purple/10 ${
                    descriptionError ? "border-red-400" : "border-line"
                  }`}
                  aria-invalid={Boolean(descriptionError)}
                  aria-describedby={
                    descriptionError ? `${action}-description-error` : undefined
                  }
                />
                {descriptionError ? (
                  <p
                    id={`${action}-description-error`}
                    className="mt-2 text-xs text-red-600"
                  >
                    {descriptionError}
                  </p>
                ) : null}
              </div>

              <button
                type="submit"
                disabled={isSubmitting}
                className="flex w-full items-center justify-center rounded-xl bg-purple px-4 py-3 text-sm font-semibold text-white shadow-sm hover:bg-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple disabled:cursor-not-allowed disabled:opacity-65"
              >
                {isSubmitting
                  ? "Processing..."
                  : formError
                    ? "Retry request"
                    : action === "deposit"
                      ? "Confirm deposit"
                      : "Send transfer"}
              </button>
              <p className="text-center text-xs leading-5 text-muted">
                Simulated funds only. Your balance updates after the server
                confirms the request.
              </p>
            </form>
          </>
        )}
      </section>
    </div>
  );
}
