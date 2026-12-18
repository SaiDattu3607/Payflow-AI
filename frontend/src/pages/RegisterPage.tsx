import { ArrowRight, Eye, EyeOff } from "lucide-react";
import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { AuthLayout } from "../components/common/AuthLayout";
import { TextField } from "../components/common/TextField";
import { useAuth } from "../context/AuthContext";
import { authErrorMessage } from "../utils/authErrors";

const PASSWORD_PATTERN =
  /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^A-Za-z0-9\s])\S{8,72}$/;

export function RegisterPage() {
  const navigate = useNavigate();
  const { register } = useAuth();
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [nameError, setNameError] = useState("");
  const [emailError, setEmailError] = useState("");
  const [passwordError, setPasswordError] = useState("");
  const [confirmPasswordError, setConfirmPasswordError] = useState("");
  const [formError, setFormError] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError("");
    let isValid = true;

    const normalizedName = name.trim();
    const normalizedEmail = email.trim().toLowerCase();

    if (!normalizedName) {
      setNameError("Enter your name.");
      isValid = false;
    } else if (normalizedName.length > 100) {
      setNameError("Your name must be 100 characters or fewer.");
      isValid = false;
    } else {
      setNameError("");
    }

    if (
      !normalizedEmail ||
      normalizedEmail.length > 320 ||
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)
    ) {
      setEmailError("Enter a valid email address.");
      isValid = false;
    } else {
      setEmailError("");
    }

    if (
      new TextEncoder().encode(password).length > 72 ||
      !PASSWORD_PATTERN.test(password)
    ) {
      setPasswordError(
        "Use 8 or more characters with uppercase and lowercase letters, a number, and a symbol. Spaces are not allowed.",
      );
      isValid = false;
    } else {
      setPasswordError("");
    }

    if (confirmPassword !== password) {
      setConfirmPasswordError("Passwords do not match.");
      isValid = false;
    } else {
      setConfirmPasswordError("");
    }

    if (!isValid) {
      return;
    }

    setIsSubmitting(true);

    try {
      const user = await register({
        name: normalizedName,
        email: normalizedEmail,
        password,
      });
      navigate("/login", {
        replace: true,
        state: { registrationComplete: true, email: user.email },
      });
    } catch (error: unknown) {
      setFormError(authErrorMessage(error, "register"));
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <AuthLayout>
      <div>
        <p className="text-sm font-medium text-purple">Get started</p>
        <h2 className="mt-2 text-2xl font-semibold tracking-tight text-ink">
          Create your account
        </h2>
        <p className="mt-2 text-sm leading-6 text-muted">
          Your simulated wallet is created when you register.
        </p>
      </div>

      {formError ? (
        <div
          className="mt-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm leading-6 text-red-700"
          role="alert"
        >
          {formError}
        </div>
      ) : null}

      <form className="mt-7 space-y-4" onSubmit={handleSubmit} noValidate>
        <TextField
          id="register-name"
          name="name"
          label="Full name"
          type="text"
          autoComplete="name"
          placeholder="Your name"
          maxLength={100}
          value={name}
          onChange={(event) => {
            setName(event.target.value);
            setNameError("");
          }}
          error={nameError}
          required
        />

        <TextField
          id="register-email"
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
          id="register-password"
          name="password"
          label="Password"
          type={showPassword ? "text" : "password"}
          autoComplete="new-password"
          placeholder="Create a strong password"
          value={password}
          onChange={(event) => {
            setPassword(event.target.value);
            setPasswordError("");
          }}
          error={passwordError}
          hint="8+ characters, with uppercase and lowercase letters, a number, and a symbol."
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

        <TextField
          id="register-confirm-password"
          name="confirmPassword"
          label="Confirm password"
          type={showConfirmPassword ? "text" : "password"}
          autoComplete="new-password"
          placeholder="Enter your password again"
          value={confirmPassword}
          onChange={(event) => {
            setConfirmPassword(event.target.value);
            setConfirmPasswordError("");
          }}
          error={confirmPasswordError}
          trailing={
            <button
              type="button"
              onClick={() => setShowConfirmPassword((visible) => !visible)}
              className="rounded-md p-1 text-muted hover:text-ink focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
              aria-label={
                showConfirmPassword
                  ? "Hide password confirmation"
                  : "Show password confirmation"
              }
              aria-pressed={showConfirmPassword}
            >
              {showConfirmPassword ? (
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
          className="mt-2 flex w-full items-center justify-center gap-2 rounded-xl bg-purple px-4 py-3 text-sm font-semibold text-white shadow-sm transition-colors hover:bg-[#5849d3] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple disabled:cursor-not-allowed disabled:opacity-65"
        >
          {isSubmitting ? "Creating account…" : "Create account"}
          {!isSubmitting ? (
            <ArrowRight aria-hidden="true" size={17} />
          ) : null}
        </button>
      </form>

      <p className="mt-6 text-center text-sm text-muted">
        Already have an account?{" "}
        <Link
          to="/login"
          className="font-semibold text-purple hover:text-[#5849d3] focus-visible:rounded-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-purple"
        >
          Sign in
        </Link>
      </p>
    </AuthLayout>
  );
}
