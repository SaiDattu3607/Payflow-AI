import { ArrowRight, Eye, EyeOff } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { AuthLayout } from "../components/common/AuthLayout";
import { TextField } from "../components/common/TextField";
import { useAuth } from "../context/AuthContext";
import { authErrorMessage } from "../utils/authErrors";

interface RegistrationState {
  registrationComplete: boolean;
  email: string;
}

function readRegistrationState(state: unknown): RegistrationState | null {
  if (typeof state !== "object" || state === null) {
    return null;
  }

  if (
    "registrationComplete" in state &&
    state.registrationComplete === true &&
    "email" in state &&
    typeof state.email === "string"
  ) {
    return { registrationComplete: true, email: state.email };
  }

  return null;
}

export function LoginPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const registrationState = readRegistrationState(location.state);
  const { login, sessionError, clearSessionError } = useAuth();
  const [email, setEmail] = useState(registrationState?.email ?? "");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [emailError, setEmailError] = useState("");
  const [passwordError, setPasswordError] = useState("");
  const [formError, setFormError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    clearSessionError();
    setFormError("");

    const normalizedEmail = email.trim().toLowerCase();
    let isValid = true;

    if (!normalizedEmail) {
      setEmailError("Enter your email address.");
      isValid = false;
    } else if (
      normalizedEmail.length > 320 ||
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)
    ) {
      setEmailError("Enter a valid email address.");
      isValid = false;
    } else {
      setEmailError("");
    }

    if (!password) {
      setPasswordError("Enter your password.");
      isValid = false;
    } else {
      setPasswordError("");
    }

    if (!isValid) {
      return;
    }

    setIsSubmitting(true);

    try {
      await login({ email: normalizedEmail, password });
      navigate("/dashboard", { replace: true });
    } catch (error: unknown) {
      setFormError(authErrorMessage(error, "login"));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <AuthLayout>
      <div>
        <p className="text-sm font-medium text-purple">Welcome back</p>
        <h2 className="mt-2 text-2xl font-semibold tracking-tight text-ink">
          Sign in to your account
        </h2>
        <p className="mt-2 text-sm leading-6 text-muted">
          Use your PayFlow AI account details to continue.
        </p>
      </div>

      {registrationState ? (
        <div
          className="mt-6 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm leading-6 text-emerald-800"
          role="status"
        >
          Your account is ready. Sign in to continue.
        </div>
      ) : null}

      {formError || sessionError ? (
        <div
          className="mt-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm leading-6 text-red-700"
          role="alert"
        >
          {formError || sessionError}
        </div>
      ) : null}

      <form className="mt-7 space-y-5" onSubmit={handleSubmit} noValidate>
        <TextField
          id="login-email"
          name="email"
          label="Email address"
          type="email"
          autoComplete="email"
          placeholder="you@example.com"
          value={email}
          onChange={(event) => {
            setEmail(event.target.value);
            setEmailError("");
          }}
          error={emailError}
          required
        />

        <TextField
          id="login-password"
          name="password"
          label="Password"
          type={showPassword ? "text" : "password"}
          autoComplete="current-password"
          placeholder="Enter your password"
          value={password}
          onChange={(event) => {
            setPassword(event.target.value);
            setPasswordError("");
          }}
          error={passwordError}
          trailing={
            <button
              type="button"
              onClick={() => setShowPassword((visible) => !visible)}
              className="rounded-md p-1 text-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
              aria-label={showPassword ? "Hide password" : "Show password"}
              aria-pressed={showPassword}
            >
              {showPassword ? (
                <EyeOff aria-hidden="true" size={18} />
              ) : (
                <Eye aria-hidden="true" size={18} />
              )}
            </button>
          }
          required
        />

        <button
          type="submit"
          disabled={isSubmitting}
          className="flex w-full items-center justify-center gap-2 rounded-xl bg-purple px-4 py-3 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple disabled:cursor-not-allowed disabled:opacity-65"
        >
          {isSubmitting ? "Signing in…" : "Sign in"}
          {!isSubmitting ? (
            <ArrowRight aria-hidden="true" size={17} />
          ) : null}
        </button>
      </form>

      <p className="mt-7 text-center text-sm text-muted">
        New to PayFlow AI?{" "}
        <Link
          to="/register"
          className="font-semibold text-purple hover:text-[#5849d3] focus-visible:rounded-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
        >
          Create an account
        </Link>
      </p>
    </AuthLayout>
  );
}
