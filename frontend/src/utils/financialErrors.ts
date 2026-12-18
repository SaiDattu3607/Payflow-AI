import { ApiError } from "../services/api";

export function financialErrorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) {
    return "Something went wrong. Please try again.";
  }

  if (error.code === "INSUFFICIENT_FUNDS") {
    return "Your available balance is too low for this transfer.";
  }

  if (error.code === "RECIPIENT_NOT_FOUND") {
    return "No PayFlow AI account was found with that email address.";
  }

  if (error.code === "SELF_TRANSFER") {
    return "You cannot transfer money to your own account.";
  }

  if (error.code === "INVALID_REQUEST") {
    return error.message || "Check the amount and details, then try again.";
  }

  if (error.code === "IDEMPOTENCY_CONFLICT") {
    return "This request conflicts with an earlier attempt. Review the details and retry.";
  }

  if (error.status === undefined) {
    return "We couldn't connect to PayFlow AI. Check that the backend is running and try again.";
  }

  if (error.status >= 500) {
    return "PayFlow AI is temporarily unavailable. Please try again shortly.";
  }

  return error.message;
}
