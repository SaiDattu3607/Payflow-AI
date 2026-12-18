# PayFlow AI Interview Preparation

This guide describes the checked-in implementation. PayFlow AI is a demonstration wallet: deposits and transfers update simulated balances only. Hosting configuration is prepared, but the application has not been deployed to public cloud URLs.

## 1. Spring Boot architecture

**Concept:** Spring Boot provides application configuration, dependency management, web routing, and integration with persistence and security libraries.

**In this project:** The application is split into controllers, services, repositories, entities, DTOs, security, and configuration. Requests enter REST controllers, services apply business rules, repositories access PostgreSQL, and DTOs form the API contract.

**Files:** `backend/src/main/java/com/payflow/PayflowApplication.java`, `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `config/`.

**Interview question:** How is the backend organized?

**Answer:** It uses a layered Spring Boot structure. Controllers handle HTTP concerns, services own business logic, repositories persist entities, and controllers return DTOs rather than exposing JPA entities.

## 2. Dependency injection

**Concept:** Dependency injection supplies an object’s dependencies instead of having the object construct them.

**In this project:** Spring creates components such as controllers and services and injects dependencies through constructors. Constructor injection makes required dependencies explicit and supports isolated tests.

**Files:** `backend/src/main/java/com/payflow/service/WalletService.java`, `backend/src/main/java/com/payflow/controller/WalletController.java`.

**Interview question:** Why use constructor injection?

**Answer:** It makes required collaborators visible, allows fields to remain final, and makes it straightforward to instantiate a service with mocks in tests.

## 3. Controller-Service-Repository pattern

**Concept:** The pattern separates HTTP handling, business rules, and persistence.

**In this project:** `TransferController` obtains the authenticated principal and request, calls categorization and wallet services, then returns an HTTP response. `WalletService` performs wallet rules and uses repositories for database work.

**Files:** `backend/src/main/java/com/payflow/controller/TransferController.java`, `backend/src/main/java/com/payflow/service/WalletService.java`, `backend/src/main/java/com/payflow/repository/WalletRepository.java`.

**Interview question:** Where would you put a transfer balance check?

**Answer:** In `WalletService`, because it is a business invariant, not an HTTP concern. The service checks the locked sender balance before updating either wallet.

## 4. JPA and Hibernate

**Concept:** JPA defines object-relational mapping APIs; Hibernate is the JPA provider that maps entities to SQL operations.

**In this project:** Entities map to PostgreSQL tables, and Spring Data JPA repositories provide queries. Flyway owns schema creation; Hibernate validates the schema rather than generating it.

**Files:** `backend/src/main/java/com/payflow/entity/`, `backend/src/main/java/com/payflow/repository/`, `backend/src/main/resources/application.yml`.

**Interview question:** Why use Flyway alongside Hibernate?

**Answer:** Flyway provides versioned, repeatable database migrations. Hibernate’s `ddl-auto: validate` checks that the mapped model is compatible without silently changing production schema.

## 5. PostgreSQL relationships

**Concept:** Relational tables use primary and foreign keys, uniqueness, checks, and indexes to enforce valid relationships and support queries.

**In this project:** The migration creates six main tables: `users`, `wallets`, `transactions`, `categories`, `budgets`, and `ai_insights`. Each wallet has one unique user. Transactions reference a receiver and optionally a sender, category, and initiating user. Budgets reference a user and category; insights reference a user. Categories are seeded by the migration. Budget storage exists, but budget-management endpoints and UI are not implemented.

**Files:** `backend/src/main/resources/db/migration/V1__create_initial_schema.sql`, `backend/src/main/java/com/payflow/entity/`.

**Interview question:** How does the schema prevent two wallets for one user?

**Answer:** `wallets.user_id` has a unique constraint and a foreign key to `users.id`; the service also creates the wallet during registration.

## 6. JWT authentication

**Concept:** A signed JSON Web Token lets a stateless API authenticate later requests without a server-side session.

**In this project:** Login returns a JWT. A filter validates the bearer token and loads the user principal; Spring Security protects the other API routes. The frontend stores the demonstration session token in `sessionStorage` and validates it through `/api/users/me` after refresh.

**Files:** `backend/src/main/java/com/payflow/security/JwtService.java`, `backend/src/main/java/com/payflow/security/JwtAuthenticationFilter.java`, `backend/src/main/java/com/payflow/config/SecurityConfig.java`, `frontend/src/context/AuthContext.tsx`, `frontend/src/utils/authToken.ts`.

**Interview question:** How does the API identify the current wallet owner?

**Answer:** The security filter validates the JWT and places the authenticated user in the security context. Controllers use that principal’s user ID instead of trusting a user ID supplied by the request.

## 7. BCrypt password hashing

**Concept:** Password hashing stores a one-way password verifier rather than the original password.

**In this project:** Spring Security’s `BCryptPasswordEncoder` hashes passwords on registration and verifies them during login. The schema also constrains stored passwords to BCrypt-shaped values.

**Files:** `backend/src/main/java/com/payflow/config/SecurityConfig.java`, `backend/src/main/java/com/payflow/service/AuthService.java`, `backend/src/main/resources/db/migration/V1__create_initial_schema.sql`.

**Interview question:** Why not encrypt passwords so they can be recovered?

**Answer:** Login only needs to verify a candidate password. BCrypt is a slow, salted one-way hash, so the application does not need to recover or store plaintext passwords.

## 8. `@Transactional`

**Concept:** A transaction commits a group of database changes atomically or rolls them back together on failure.

**In this project:** Deposit updates the wallet and creates its transaction record in one transaction. Transfer debits one wallet, credits another, and records the transaction together.

**Files:** `backend/src/main/java/com/payflow/service/WalletService.java`.

**Interview question:** What happens if persisting the transfer record fails?

**Answer:** The exception aborts the service transaction, so the wallet balance changes are rolled back instead of leaving a partial transfer.

## 9. Database locking

**Concept:** Pessimistic row locks serialize conflicting changes to the same database rows.

**In this project:** `WalletRepository` uses `PESSIMISTIC_WRITE` to lock wallets. The query orders by user ID to acquire multiple locks consistently, reducing deadlock risk; the service checks available funds while locks are held.

**Files:** `backend/src/main/java/com/payflow/repository/WalletRepository.java`, `backend/src/main/java/com/payflow/service/WalletService.java`.

**Interview question:** How does the transfer prevent concurrent overspending?

**Answer:** Concurrent transfers lock the sender wallet before reading and changing its balance. A later request sees the committed balance and fails if there are insufficient funds.

## 10. Idempotency

**Concept:** An idempotency key lets a client retry a request without repeating its side effect.

**In this project:** Deposits and transfers require an `Idempotency-Key`. The server stores it with the initiating user under a unique constraint, replays a matching prior result, and rejects reuse for a different request.

**Files:** `backend/src/main/java/com/payflow/service/WalletService.java`, `backend/src/main/java/com/payflow/entity/WalletTransaction.java`, `backend/src/main/resources/db/migration/V1__create_initial_schema.sql`, `frontend/src/components/dashboard/FinancialActionDialog.tsx`.

**Interview question:** What prevents the same key being used concurrently twice?

**Answer:** The database uniqueness constraint is the final guard. The service checks for an earlier result and performs a second check under wallet locks; a duplicate-key conflict cannot commit a second transaction.

## 11. `BigDecimal` versus `double`

**Concept:** Binary floating-point types cannot exactly represent many decimal fractions, which makes them unsuitable for monetary arithmetic.

**In this project:** Java money fields and calculations use `BigDecimal`; PostgreSQL stores amounts as `NUMERIC(19,2)`. Analytics aggregates database values and converts missing totals to decimal zero.

**Files:** `backend/src/main/java/com/payflow/entity/Wallet.java`, `backend/src/main/java/com/payflow/entity/WalletTransaction.java`, `backend/src/main/java/com/payflow/service/AnalyticsService.java`, `backend/src/main/resources/db/migration/V1__create_initial_schema.sql`.

**Interview question:** Why use `BigDecimal` for INR?

**Answer:** It preserves decimal precision and supports explicit scale and rounding. `double` can introduce binary rounding errors into wallet balances.

## 12. REST APIs

**Concept:** REST APIs expose resources and operations over HTTP using methods, status codes, and structured representations.

**In this project:** Spring MVC controllers expose auth, wallet, transfer, transaction, analytics, category, user, and AI routes. Request validation, authenticated ownership, pagination, and centralized error responses are handled server-side.

**Files:** `backend/src/main/java/com/payflow/controller/`, `backend/src/main/java/com/payflow/exception/GlobalExceptionHandler.java`.

**Interview question:** How are private transaction records protected?

**Answer:** The controller passes the authenticated principal’s user ID to `TransactionQueryService`, which applies user-scoped queries and returns not-found for inaccessible records.

## 13. React components and hooks

**Concept:** Components compose UI; hooks let function components use state, effects, and reusable stateful logic.

**In this project:** Pages compose reusable form, chart, wallet, and transaction components. Hooks load wallet/dashboard data and track financial refresh events. Context shares authentication and financial-action state.

**Files:** `frontend/src/pages/`, `frontend/src/components/`, `frontend/src/hooks/`, `frontend/src/context/`.

**Interview question:** How do successful wallet actions refresh the UI?

**Answer:** The action dialog dispatches the financial refresh event after the API confirms success. Data hooks subscribe to the refresh version and reload their backend data.

## 14. TypeScript

**Concept:** TypeScript checks types during development and compilation while producing JavaScript for the browser.

**In this project:** Strict TypeScript types describe API requests and responses, and the Vite build runs `tsc -b` before bundling.

**Files:** `frontend/tsconfig*.json`, `frontend/src/types/api.ts`, `frontend/src/services/financialApi.ts`, `frontend/package.json`.

**Interview question:** What do frontend API types protect against?

**Answer:** They catch mismatches between components and the expected request/response shapes during the build. They do not replace backend validation or runtime authorization.

## 15. Axios and API integration

**Concept:** An HTTP client centralizes requests, headers, response handling, and error behavior.

**In this project:** One Axios instance uses `VITE_API_BASE_URL`, attaches the session bearer token, translates common API failures, and clears authentication on unauthorized responses.

**Files:** `frontend/src/services/api.ts`, `frontend/src/services/financialApi.ts`, `frontend/src/utils/apiErrorMessage.ts`.

**Interview question:** What happens when an API request returns HTTP 401?

**Answer:** The interceptor clears the stored token and emits an unauthorized event; the auth context clears the in-memory user state so protected routes no longer remain authenticated.

## 16. Recharts

**Concept:** Recharts provides composable React chart primitives for responsive data visualizations.

**In this project:** The dashboard uses a spending chart, and Analytics renders category and monthly-trend visualizations using responses from analytics APIs rather than invented financial totals.

**Files:** `frontend/src/components/dashboard/SpendingChart.tsx`, `frontend/src/pages/AnalyticsPage.tsx`.

**Interview question:** Where are the analytics totals calculated?

**Answer:** The backend’s `AnalyticsService` and PostgreSQL queries calculate them. Recharts only renders the returned values.

## 17. Gemini API integration

**Concept:** A backend integration can call an external language model while keeping credentials and private application data off the browser.

**In this project:** `AiService` obtains an authenticated user’s financial context, then `GeminiClient` calls Google’s Gemini API with timeouts, an instruction, and `store: false`. The API key is configured only on the backend. Gemini is not used for transaction categorization.

**Files:** `backend/src/main/java/com/payflow/service/AiService.java`, `backend/src/main/java/com/payflow/service/FinancialContextService.java`, `backend/src/main/java/com/payflow/service/GeminiClient.java`, `backend/src/main/java/com/payflow/config/GeminiConfig.java`, `frontend/src/services/aiApi.ts`.

**Interview question:** What data does Gemini receive?

**Answer:** The backend sends minimized, calculated financial context for the authenticated user and the question. It does not send the user’s password, JWT, email, full transaction records, or transaction descriptions.

## 18. AI hallucination prevention

**Concept:** A language model can generate unsupported facts; the application should constrain its inputs and clearly handle missing data.

**In this project:** The backend calculates amounts, comparisons, category totals, trends, and statistical unusual-transaction indicators. The prompt requires the model to use supplied facts only, distinguish suggestions, and avoid fraud claims. The assistant is read-only; missing Gemini configuration or provider failure produces an API error rather than changing financial state.

**Files:** `backend/src/main/java/com/payflow/service/FinancialContextService.java`, `backend/src/main/java/com/payflow/service/AiService.java`, `backend/src/main/java/com/payflow/service/GeminiClient.java`, `backend/src/main/java/com/payflow/dto/FinancialContext.java`.

**Interview question:** Can Gemini decide a wallet balance or mark a transaction as fraud?

**Answer:** No. Wallet and analytics calculations are backend/database responsibilities, the AI has no write tools, and unusual activity is described only as a statistical indicator—not confirmed fraud.

## 19. Docker

**Concept:** Containers package an application and runtime; Compose runs related services with configured networks, storage, and readiness checks.

**In this project:** The backend uses a Maven build stage and a Java 21 JRE runtime stage, runs as a non-root user, and does not copy local `.env` files. Compose runs PostgreSQL with a persistent volume and health check, then waits for it before starting the backend.

**Files:** `backend/Dockerfile`, `backend/.dockerignore`, `docker-compose.yml`, `README.md`.

**Interview question:** Why use a multi-stage Docker build?

**Answer:** Maven and the source are needed only to build the JAR. The runtime image contains the JRE and application JAR rather than the build toolchain.

## 20. Cloud deployment

**Concept:** A deployment separates browser-hosted assets, an API service, and a managed database, each configured through platform environment variables.

**In this project:** Production settings are prepared for Render’s Docker runtime and dynamic `PORT`, Neon’s SSL JDBC connection and Flyway migrations, and Vercel’s Vite build with SPA route rewrites. CORS is set from `APP_CORS_ALLOWED_ORIGINS`; the Gemini key remains backend-only.

**Files:** `backend/src/main/resources/application-prod.yml`, `backend/Dockerfile`, `frontend/vercel.json`, `frontend/.env.example`, `README.md`.

**Interview question:** Is the application already deployed to Render, Neon, and Vercel?

**Answer:** No public deployment has been completed or verified. The code and environment-variable instructions are prepared; actual URLs and end-to-end cloud checks still require creating the services in the owner’s accounts.
