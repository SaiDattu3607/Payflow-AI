import { ApiError } from "../services/api";

export function apiErrorMessage(error: unknown) {
  if (!(error instanceof ApiError)) {
    return "Unable to load your financial information. Please try again.";
  }

  if (error.status === undefined) {
    return "We couldn't connect to PayFlow AI. Check that the backend is running and try again.";
  }

  if (error.status >= 500) {
    return "PayFlow AI is temporarily unavailable. Please try again shortly.";
  }

  return error.message;
}
