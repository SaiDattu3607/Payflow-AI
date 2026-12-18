# PayFlow AI

PayFlow AI is a demonstration digital wallet and financial intelligence application. Users can register, manage simulated wallet funds, transfer funds to other registered users, inspect transaction history and analytics, and ask an AI assistant about calculated spending information.

> **Demo only:** balances and transfers are simulated database records. The project does not connect to banks, UPI, cards, or payment gateways and must not be used to hold real money.

## Features

- JWT-based registration, login, and protected routes.
- One simulated INR wallet per user.
- Simulated deposits and transfers with atomic database updates, wallet locking, and idempotency keys.
- User-scoped, searchable, filterable, paginated transaction history, detail views, and CSV export.
- Backend-calculated income, spending, category totals, monthly trends, and comparisons.
- AI financial chat and stored monthly insights, using minimized backend-calculated context.
- Deterministic automatic transaction categorization from descriptions, with an `Other` fallback.
- Responsive dashboard, wallet, transactions, analytics, and AI assistant pages.

## Technology

| Area | Technologies |
| --- | --- |
| Frontend | React, TypeScript, Vite, Tailwind CSS, Axios, React Router, Recharts, Lucide React |
| Backend | Java 21, Spring Boot 3.5, Spring Web, Spring Security, Spring Data JPA, Hibernate, Bean Validation |
| Database | PostgreSQL, Flyway |
| Authentication | JWT, BCrypt |
| AI | Google Gemini API, called only by the backend |
| DevOps and hosting configuration | Docker, Docker Compose, GitHub Actions, Vercel, Render, Neon |

## Architecture

```mermaid
flowchart LR
    Browser["React + TypeScript frontend<br/>Vite / Vercel"]
    API["Spring Boot REST API<br/>Render / Docker"]
    DB[("PostgreSQL<br/>Neon or local Compose")]
    Gemini["Gemini API"]

    Browser -->|"HTTPS + JWT"| API
    API -->|"JPA / SQL"| DB
    API -->|"Minimized financial context"| Gemini
```

The backend owns financial calculations and wallet writes. Gemini can explain supplied context but has no wallet or database write capability. Transaction descriptions are not sent to Gemini.

## Backend design

The backend follows a layered structure:

```text
Controller -> Service -> Repository -> PostgreSQL
```

Controllers accept validated request DTOs and return response DTOs. Services implement business rules. Spring Data repositories read and update entities. Flyway owns schema evolution; Hibernate validates the mapped schema at startup.

## Database design

The initial Flyway migration creates six main tables:

| Table | Purpose and relationships |
| --- | --- |
| `users` | Account identity, normalized unique email, and BCrypt password hash. |
| `wallets` | Simulated balance and timestamps; a unique foreign key ensures at most one wallet per user. |
| `transactions` | Deposit and transfer ledger; references sender, receiver, initiator, and optional category; includes idempotency key and constraints. |
| `categories` | Seeded category names referenced by transactions and budgets. |
| `budgets` | User/category/month budget limits. The table exists, but budget-management API and UI are not implemented. |
| `ai_insights` | Generated monthly insight records associated with one user and reference month. |

Amounts use `NUMERIC(19,2)` in PostgreSQL and `BigDecimal` in Java. Transfer records reference both sender and receiver; deposit records have no sender.

## API overview

Except for registration, login, and the health endpoint, the API requires `Authorization: Bearer <JWT>`. User-scoped resources derive the current user from the authenticated principal.

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Register a user and create a wallet. |
| `POST` | `/api/auth/login` | Authenticate and return a JWT and user summary. |
| `GET` | `/api/users/me` | Return the authenticated user's profile. |
| `GET` | `/api/wallet` | Read the authenticated user's wallet. |
| `POST` | `/api/wallet/deposits` | Add simulated funds; requires `Idempotency-Key`. |
| `POST` | `/api/transfers` | Transfer simulated funds to another user; requires `Idempotency-Key`. |
| `GET` | `/api/transactions` | Search/filter and paginate the user's history. |
| `GET` | `/api/transactions/{transactionId}` | Read an accessible transaction. |
| `GET` | `/api/transactions/export` | Download filtered user-scoped CSV. |
| `GET` | `/api/categories` | List transaction categories. |
| `GET` | `/api/analytics/summary?month=YYYY-MM` | Monthly income, spending, net, counts, and comparison. |
| `GET` | `/api/analytics/categories?month=YYYY-MM` | Spending by category. |
| `GET` | `/api/analytics/monthly-trend?months=6` | Monthly income and spending trend. |
| `POST` | `/api/ai/chat` | Ask a financial question using the authenticated user's context. |
| `POST` | `/api/ai/insights/monthly?month=YYYY-MM` | Generate and save a monthly AI insight. |
| `GET` | `/api/ai/insights?month=YYYY-MM` | Retrieve the user's saved insights. |
| `GET` | `/actuator/health` | Health check used by local development and hosting. |

Example registration:

```http
POST /api/auth/register
Content-Type: application/json

{
  "name": "Example User",
  "email": "user@example.test",
  "password": "<strong-password>"
}
```

Passwords must be 8–72 non-whitespace characters and include uppercase, lowercase, a number, and a symbol.

Example login:

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "user@example.test",
  "password": "<strong-password>"
}
```

Example simulated deposit:

```http
POST /api/wallet/deposits
Authorization: Bearer <JWT>
Idempotency-Key: <unique-key>
Content-Type: application/json

{
  "amount": "250.00",
  "description": "Demo funds"
}
```

Example transfer:

```http
POST /api/transfers
Authorization: Bearer <JWT>
Idempotency-Key: <unique-key>
Content-Type: application/json

{
  "recipientEmail": "recipient@example.test",
  "amount": "25.00",
  "description": "Dinner"
}
```

Transaction filters are sent to the backend, for example:

```text
GET /api/transactions?page=0&size=10&search=dinner&type=TRANSFER&status=COMPLETED&from=2026-12-01&to=2026-12-31
```

For analytics, deposits count as income and outgoing transfers count as spending. Incoming transfers are not counted again as income. AI requests use backend-provided figures and never perform wallet operations.

## Local development

### Prerequisites

- Git
- Docker Desktop with Docker Compose (recommended for PostgreSQL and backend)
- Node.js 22 and npm
- Java 21 and the Maven wrapper if running backend tests locally

### Start the backend and database

From the repository root, copy `.env.example` to `.env`. Set a local `POSTGRES_PASSWORD` and a private `JWT_SECRET` of at least 32 bytes. `GEMINI_API_KEY` is optional and is only needed for Gemini features.

```powershell
Copy-Item .env.example .env
# Edit .env and replace the example values with local values.
docker compose up --build -d
Invoke-RestMethod http://localhost:8080/actuator/health
```

Compose starts PostgreSQL with a persistent volume and health check, then starts the backend after the database is healthy. Flyway runs migrations at backend startup.

### Start the frontend

In another terminal:

```powershell
Copy-Item frontend\.env.example frontend\.env.local
Set-Location frontend
npm ci
npm run dev
```

Open the Vite URL printed in the terminal. The copied Vite environment file configures the API base URL as `http://localhost:8080`.

Stop Docker services and keep database data:

```powershell
docker compose down
```

Remove the local database volume and its data only when desired:

```powershell
docker compose down --volumes
```

The Compose file binds its ports to loopback for local development. Do not expose its database port publicly.

## Docker

The backend image uses a Maven build stage and a lightweight Java 21 runtime stage, and runs as a non-root user. The Docker build context excludes local environment files. Compose runs PostgreSQL 17 and the backend; the frontend stays independently runnable with Vite or deployable to Vercel.

```powershell
Copy-Item .env.example .env
# Configure POSTGRES_PASSWORD and JWT_SECRET in .env.
docker compose up --build -d
docker compose ps
Invoke-RestMethod http://localhost:8080/actuator/health
docker compose down
```

## Environment variables

Use placeholders only in documentation. Set real values in ignored local `.env` files or the hosting provider's secret/environment settings.

| Variable | Example/placeholder | Used by |
| --- | --- | --- |
| `POSTGRES_USER` | `payflow_dev` | Local Compose database |
| `POSTGRES_PASSWORD` | `<local-database-password>` | Local Compose database and backend |
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/payflow` | Local backend fallback |
| `DATABASE_USERNAME` | `payflow_dev` | Local backend fallback |
| `DATABASE_PASSWORD` | `<local-database-password>` | Local backend fallback |
| `SPRING_PROFILES_ACTIVE` | `prod` | Render backend |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<neon-host>/<database>?sslmode=require` | Render backend |
| `SPRING_DATASOURCE_USERNAME` | `<neon-username>` | Render backend |
| `SPRING_DATASOURCE_PASSWORD` | `<neon-password>` | Render backend |
| `JWT_SECRET` | `<private-random-secret-at-least-32-bytes>` | Backend only |
| `JWT_EXPIRATION` | `86400000` | Backend; milliseconds |
| `GEMINI_API_KEY` | `<backend-only-gemini-key>` | Backend only; optional |
| `GEMINI_MODEL` | `gemini-4-hydrogen` | Backend |
| `APP_CORS_ALLOWED_ORIGINS` | `https://<your-vercel-origin>` | Render backend; exact origin(s), comma-separated |
| `PORT` | `<provided-by-render>` | Render backend; Render sets this |
| `VITE_API_BASE_URL` | `https://<your-render-service-domain>` | Vercel frontend build |

Never put JWT or Gemini secrets in Vercel variables or any `VITE_*` variable. The production profile requires Neon datasource credentials, forces SSL, and does not trust localhost origins by default.

## Testing

### Backend

The integration tests use PostgreSQL. Start a local PostgreSQL 17 database and provide the connection and signing-key environment values before running the Maven wrapper:

```powershell
Set-Location backend
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/payflow"
$env:SPRING_DATASOURCE_USERNAME = "<test-database-user>"
$env:SPRING_DATASOURCE_PASSWORD = "<test-database-password>"
$env:JWT_SECRET = "<test-only-secret-at-least-32-bytes>"
.\mvnw.cmd test
```

The GitHub Actions workflow starts an ephemeral PostgreSQL service and runs these tests automatically.

### Frontend

```powershell
Set-Location frontend
npm ci
$env:VITE_API_BASE_URL = "http://localhost:8080"
npm run build
```

## Deployment

Production configuration and setup instructions for Neon, Render, and Vercel are in this README's [cloud deployment guide](#cloud-deployment-setup). The app has **not** been deployed to or verified at public URLs. Add real frontend/backend URLs here only after deploying and testing them.

### Cloud deployment setup

1. Create a Neon project. Use its direct connection host and database name to configure `SPRING_DATASOURCE_URL` with `?sslmode=require`; configure the separate Neon username and password in Render.
2. Create a Render Web Service from this repository using Docker and set the service root directory to `backend`. Set the health check path to `/actuator/health`, set `SPRING_PROFILES_ACTIVE=prod`, and configure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`, `GEMINI_API_KEY`, `GEMINI_MODEL`, and `APP_CORS_ALLOWED_ORIGINS` in Render's environment settings. Render supplies `PORT`. A Gemini key is optional; AI endpoints report unavailable until configured.
3. Generate a unique `JWT_SECRET` privately (for example with PowerShell `RandomNumberGenerator`) and enter it directly in Render. Do not put the output in this repository.
4. Create a Vercel project from this repository with root directory `frontend`. Use the Vite build command `npm run build` and output directory `dist`. Set `VITE_API_BASE_URL` to the Render service's public base URL and deploy.
5. Set `APP_CORS_ALLOWED_ORIGINS` in Render to the exact Vercel origin (scheme and hostname, no path), then redeploy the backend.
6. Verify the actual public frontend, Render `/actuator/health`, registration, login, protected wallet, simulated deposit and transfer, transaction history, and analytics. Verify AI only if a Gemini key is configured. Do not report these checks as passed before running them.

The included `frontend/vercel.json` rewrites client-side routes to `index.html` for direct navigation and refresh. Review current Neon, Render, and Vercel free-tier limits; services may sleep, have limited compute or storage, and impose database backup/retention restrictions.

## Screenshots

Screenshots are not included yet. Add reviewed, non-sensitive captures at these paths:

- `docs/screenshots/login.png`
- `docs/screenshots/dashboard.png`
- `docs/screenshots/wallet.png`
- `docs/screenshots/transaction-history.png`
- `docs/screenshots/analytics.png`
- `docs/screenshots/ai-assistant.png`

Do not capture real personal, account, or secret information.

## Project completion report

### Completed

- Authentication, protected frontend routes, simulated wallet deposits and transfers.
- Transaction history, filtering, pagination, CSV export, and user-scoped analytics.
- Read-only Gemini financial assistant and stored monthly insight flow, with backend-calculated context.
- Local deterministic transaction categorization.
- Docker Compose local backend/database setup, production configuration files, Vercel route fallback, and CI workflow.

### Partially completed or awaiting verification

- Neon/Render/Vercel configuration is prepared, but public services have not been created or tested; no deployment URLs are claimed.
- The GitHub Actions workflow is configured but has not yet run on GitHub; its backend and frontend commands passed locally.
- Live Gemini provider behavior has not been tested with a configured production key.
- Screenshot locations are documented, but screenshots have not yet been captured.
- The `budgets` table exists, but budgeting endpoints and UI are not implemented.

### Not implemented (intentionally out of scope)

- Real banking, UPI, card, or payment-gateway integrations. All funds are simulated.
