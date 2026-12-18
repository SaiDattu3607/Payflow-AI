import { ApiError } from "../services/api";

export type AuthAction = "login" | "register";

export function authErrorMessage(error: unknown, action: AuthAction): string {
  if (!(error instanceof ApiError)) {
    return "Something went wrong. Please try again.";
  }

  if (error.code === "INVALID_CREDENTIALS") {
    return "The email or password is incorrect.";
  }

  if (error.code === "DUPLICATE_EMAIL") {
    return "An account with this email already exists. Try signing in instead.";
  }

  if (error.code === "INVALID_REQUEST") {
    return action === "register"
      ? "Please check your details and password requirements."
      : "Enter a valid email address and password.";
  }

  if (error.status === undefined) {
    return "We couldn't connect to PayFlow AI. Check that the backend is running and try again.";
  }

  if (error.status >= 500) {
    return "PayFlow AI is temporarily unavailable. Please try again shortly.";
  }

  return error.message;
}
