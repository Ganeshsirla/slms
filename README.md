# Smart Library Management System (SLMS)

A complete campus library system, built as a final-year project: **Spring Boot 3 + React 18 + MySQL 8**, four
explainable "smart" features, role-based security, and a one-command Docker start.

Unlike a CRUD catalogue, SLMS models real library operations — physical copies, membership approval, waitlists with
24-hour holds, fines with a grace period and waivers, an audit trail, and settings instead of hard-coded rules — and
adds four algorithms whose maths is written down, unit tested and visible in the UI.

![Catalogue with smart search](docs/screenshots/catalogue.png)

![Librarian dashboard: circulation, risk list, acquisition advice](docs/screenshots/dashboard.png)

---

## Contents

- [Features](#features)
- [The four smart features](#the-four-smart-features)
- [Tech stack](#tech-stack)
- [Quick start with Docker](#quick-start-with-docker)
- [Running without Docker](#running-without-docker)
- [Put it on the internet (shareable URL)](#put-it-on-the-internet-shareable-url)
- [Demo accounts](#demo-accounts)
- [Project structure](#project-structure)
- [API documentation](#api-documentation)
- [Tests](#tests)
- [Business rules live in settings](#business-rules-live-in-settings)
- [Assumptions and limitations](#assumptions-and-limitations)
- [Deliverables checklist](#deliverables-checklist)

---

## Features

### Everyone (public)
- Catalogue browsing with category, language, availability and sort filters, and pagination.
- **Natural-language smart search**: synonyms, typo tolerance, relevance ranking, match explanations.
- Title detail with copies, shelf locations, reviews and live availability.
- Membership request form (creates a `PENDING` account that staff must approve).

### Students
- Personal dashboard: active loans with days left, fines, reservations and recommendations.
- Borrow a copy yourself (queued behind the same rules staff enforce) and renew where allowed.
- Join a waitlist for a fully borrowed title; see your queue position and 24-hour holds.
- Return request view, fine list, online fine settlement request, and complete loan history.
- Recommendations **with reasons** and a review form for titles you have actually returned.
- In-app notifications (due soon, overdue, hold ready, fine added, membership approved).

### Librarians
- Circulation desk: issue by member + copy **or by scanning an accession QR code**, return with condition
  (`GOOD` / `FAIR` / `DAMAGED` / `LOST`), renew, and see fines calculated automatically.
- Staff dashboard: loans today, overdue exposure, active/pending members, fines collected, high-risk loans,
  monthly borrowing chart, most borrowed titles, collection mix, acquisition advice and the at-risk list.
- Members: approve/reject, extend membership, block/unblock, change tier.
- Catalogue management: titles, ISBN lookup (Open Library), copies, condition and withdrawal.
- Fines: settle with a payment method or waive with a mandatory reason.
- CSV reports: overdue, inventory, members, circulation by month; print-friendly views.
- Nudge a risky borrower (in-app + email attempt, both logged).

### Administrators
- Everything librarians can do, plus user and role management.
- System settings editor — every threshold, limit, rate and duration is editable at runtime.
- Audit log of privileged actions with actor, entity, before/after values.
- Acquisition forecasting panel and all reports.

### Security
- Stateless JWT access tokens (30 min) with silent refresh (7 days), BCrypt hashes, login rate limiting.
- Role rules enforced in Spring Security **and** in services; a student's own member id always comes from the
  token, never from a request parameter, so one student can never read another's loans, fines or reservations.
- Every privileged mutation writes an audit row.

---

## The four smart features

| Feature | Algorithm | Where |
|---|---|---|
| **Smart search** | Tokenisation + domain synonyms + Levenshtein typo tolerance, weighted field scoring | `SmartSearchService`, `SearchRanker` |
| **Recommendations** | Mean TF-IDF cosine (0.65) + normalised co-borrow counts (0.35), with per-item reasons and cold-start fallback | `RecommendationService`, `RecommenderCore` |
| **Overdue risk** | Logistic regression with documented coefficients over 5 real features, bands from settings | `RiskService` |
| **Acquisition forecast** | 3-month moving average vs 12-month average + least-squares slope → `BUY_MORE` / `WEED` / `STEADY` | `ForecastService` |

Formulas, weights, worked examples and the justification for each design choice are in
**[docs/smart-features.md](docs/smart-features.md)**. Honest limitations and "how I would validate it with real data"
notes are in **[docs/report-notes.md](docs/report-notes.md)**.

Try it in the running app:

- Search `easy book on operating systems for beginners` → *Operating Systems: Three Easy Pieces* first, with a
  match score. Try `operatng systems`: the typo is still matched, and because both operating-systems titles then have
  the same relevance, the documented availability/rating tie-break decides the order — a good thing to explain in the
  viva.
- Log in as the student → **For you** → each card explains *why* it was recommended and shows the content and
  co-borrow scores.
- Log in as the librarian → **Dashboard** → "At-risk loans" (worst first, probability and band) and
  "Acquisition advice" (`Computer Science — demand is 51% above the yearly average; order more copies`).

---

## Tech stack

| Layer | Choice |
|---|---|
| Backend | Java 25, Spring Boot 3.5.16, Spring Web, Spring Security (JWT), Spring Data JPA, Bean Validation, Lombok, Maven |
| Database | MySQL 8, Flyway migrations (`ddl-auto: none`), H2 profile for zero-setup demos |
| Frontend | React 18, Vite 5, React Router 6, Axios, Tailwind CSS 3, Recharts |
| Docs/API | springdoc-openapi (Swagger UI), `.http` collection, Mermaid diagrams |
| Tests | JUnit 5, Mockito, AssertJ, H2-backed `@DataJpaTest` |
| Extras | ZXing (QR codes), Open Library REST (ISBN metadata) |
| Packaging | Docker Compose: MySQL + Spring Boot + nginx serving the SPA and proxying `/api` |

---

## Quick start with Docker

```bash
cp .env.example .env          # then change the passwords and JWT secret
docker compose up --build
```

- App: <http://localhost:3000>
- API + Swagger UI: <http://localhost:8080/swagger-ui.html>
- MySQL: `localhost:3306` (database `slms`)

The backend waits for MySQL's health check, Flyway creates the schema, and (with `SEED_DATA=true`) the demo library is
generated: **50 titles, 146 copies, 20 members and 12 months of loans** with dates relative to today.

To start empty, set `SEED_DATA=false` in `.env` and `docker compose up -d --build`.

---

## Running without Docker

Useful for marking, viva demos or a laptop without Docker. Two terminals, no MySQL needed.

The backend requires JDK 25; Docker builds and runs it with Java 25 as well.

**Backend (H2 in-memory profile):**

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev,h2
```

**Frontend:**

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:3000>. Vite proxies `/api` to `http://localhost:8080`.

> The `h2` profile is an addition for demonstration only: Flyway is disabled and the schema is created by Hibernate.
> The real schema is the MySQL migration in `backend/src/main/resources/db/migration/`.

**Against MySQL instead of H2:**

```bash
# application-dev.yml reads these
export DB_URL="jdbc:mysql://localhost:3306/slms?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USER=slms DB_PASSWORD=yourpassword
export JWT_SECRET="at-least-32-characters-long-secret-value"
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

---

## Put it on the internet (shareable URL)

The dev-server preview inside Freebuff is private to its signed-in owner — its URL returns `403` to everyone else, so
it cannot be sent to a guide or examiner. For a link you can actually share, deploy the stack to a host that runs
Docker. The repository is already set up for [Railway](https://railway.com): `backend/railway.json` and
`frontend/railway.json` describe the two services, and the frontend's nginx container proxies `/api` to the backend
over Railway's private network, so **one public URL serves the whole app**.

### 1. Push the project to GitHub

```bash
git add . && git commit -m "SLMS"
git remote add origin git@github.com:<you>/slms.git
git push -u origin main
```

`.gitignore` already keeps `target/`, `node_modules/`, `dist/` and `.env` out of the repo.

### 2. Create the project and the database

Railway → **New Project → Deploy from GitHub repo** → pick the repo, then **Create → Database → MySQL**. The database
service injects `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, `MYSQLPASSWORD` and `MYSQLDATABASE` into the project.

### 3. Backend service

**Create → GitHub Repo → the same repo**, then in that service:

- **Settings → Root Directory**: `backend` — this is what makes `backend/railway.json` and `backend/Dockerfile` apply.
- **Variables → Raw Editor**, paste (replace `MySQL` with your database service's name if you renamed it):

```
MYSQLHOST=${{MySQL.MYSQLHOST}}
MYSQLPORT=${{MySQL.MYSQLPORT}}
MYSQLDATABASE=${{MySQL.MYSQLDATABASE}}
MYSQLUSER=${{MySQL.MYSQLUSER}}
MYSQLPASSWORD=${{MySQL.MYSQLPASSWORD}}
JWT_SECRET=<output of: openssl rand -base64 48>
CORS_ORIGINS=https://<your frontend domain from step 5>
SEED_DATA=true
```

`application.yml` reads `DB_URL`/`DB_USER`/`DB_PASSWORD` first and falls back to those `MYSQL*` names, so no JDBC URL
has to be assembled by hand. The first build takes 4–6 minutes (Maven downloads dependencies), then Flyway creates the
schema and the seeder loads the demo library.

### 4. Frontend service

**Create → GitHub Repo → the same repo**, Root Directory `frontend`, variables:

```
BACKEND_UPSTREAM=<backend service name>.railway.internal:8080
```

This is rendered into `frontend/nginx.conf.template` when the container starts (`backend:8080` by default, which is
what `docker compose` uses).

### 5. Give it a URL

Frontend service → **Settings → Networking → Generate Domain** → copy the URL, paste it into the backend's
`CORS_ORIGINS`, and redeploy the backend. Open the frontend URL: **that is the link to share**. Generate a domain for
the backend as well if you also want Swagger UI reachable at `/swagger-ui.html`.

### Demo hygiene and cost

- `SEED_DATA=true` fills the library on the first start against an empty database; later redeploys keep the data. To
  reset the demo, delete the MySQL service and add a fresh one.
- The passwords in [Demo accounts](#demo-accounts) are public on purpose — do not put real data in a public demo.
- Railway's trial has limited credit and cheaper plans sleep when idle, so the first request after a pause is slow.
- Set `JWT_SECRET` to a fresh random value. The fallback in `application.yml` is public, so leaving it would let anyone
  forge tokens against your deployment.

### Other hosts

**Render** has no managed MySQL: deploy `backend/` as a Docker web service against an external MySQL (Aiven's free tier
works), set the same variables, then host `frontend/dist` as a static site with `VITE_API_BASE_URL=https://<api host>`
at build time and add the static site's origin to `CORS_ORIGINS`. The same two settings work on Netlify, Cloudflare
Pages, Vercel or a college nginx server.

Any Docker host works: `docker compose up --build` with `CORS_ORIGINS` set to the public origin is all it needs.

---

## Demo accounts

| Role | Email | Password |
|---|---|---|
| Student | `aarav.mehta@student.slms.local` | `password123` |
| Librarian | `librarian@slms.local` | `password123` |
| Admin | `admin@slms.local` | `password123` |

Other seeded students follow `first.last@student.slms.local` (e.g. `ananya.rao@student.slms.local`). Two accounts are
left `PENDING` so the approval flow can be demonstrated. The sign-in page has one-click buttons for the three main
accounts.

---

## Project structure

```
.
├── backend/
│   ├── src/main/java/com/slms/
│   │   ├── config/         Security, CORS, OpenAPI, DataSeeder, scheduled jobs
│   │   ├── domain/         JPA entities and enums
│   │   ├── dto/            Request/response records grouped per area (no entity leaks)
│   │   ├── repository/     Spring Data repositories + catalogue Specification
│   │   ├── service/        Business rules and the four smart algorithms
│   │   ├── web/            REST controllers
│   │   └── security/       JWT filter, token service, current-user resolution
│   ├── src/main/resources/
│   │   ├── db/migration/   Flyway V1 schema, V2 reference data (categories, settings)
│   │   └── application*.yml
│   └── src/test/java/      45 unit + slice tests
├── frontend/
│   └── src/
│       ├── api/            Axios client with silent refresh, endpoint wrappers
│       ├── auth/           Auth context and route guards
│       ├── components/     Layout, cards, search bar, covers, toasts, UI primitives
│       └── pages/          public/, student/, staff/
├── docs/                   ER diagram, use cases, sequence diagrams, smart features, report notes, API collection, screenshots
├── docker-compose.yml
└── .env.example
```

---

## API documentation

- **Swagger UI:** <http://localhost:8080/swagger-ui.html> (JWT bearer auth is wired into the "Authorize" button).
- **OpenAPI JSON:** `/v3/api-docs`.
- **Runnable requests:** [docs/api.http](docs/api.http) — VS Code REST Client or IntelliJ HTTP client, top to bottom.
- Responses use a consistent envelope `{ success, message, data, timestamp, path }`; validation errors list field
  messages. Pagination is `page`, `size`, `sort` with a `content/totalElements/totalPages` payload.

Main groups: `/auth`, `/books`, `/categories`, `/members`, `/loans`, `/reservations`, `/fines`, `/reviews`,
`/recommendations`, `/notifications`, `/admin/*` (settings, users, audit, dashboard, reports), `/qr`.

---

## Tests

```bash
cd backend && mvn test
```

```
Tests run: 45, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

| Test class | What it pins down |
|---|---|
| `SearchRankerTest` | Tokenisation, natural-language ordering, typo tolerance, synonyms, availability tie-breaks |
| `RecommenderCoreTest` | TF-IDF cosine, blend weights, cap, cold-start behaviour |
| `RiskServiceTest` | Hand-computed sigmoid values, tier ordering, day cap, band thresholds |
| `ForecastServiceTest` | Moving average, short series, rising/falling slopes, flat series |
| `FineServiceTest` | Grace period, per-day rate, cap, one fine per loan |
| `LoanServiceTest` | Tier limits, expiry, blocks, renewals, reserved copies |
| `ReturnLoanTest` | Return shelves the copy, charges late fines, damaged copies leave the shelf, queue hand-off |
| `ReservationServiceTest` | FIFO positions, duplicate join, hold expiry and resequencing |
| `CatalogueSpecificationTest` | Availability/category filters against a real H2 schema |

---

## Business rules live in settings

Nothing important is hard-coded. The admin **Settings** screen edits `system_settings` rows, and
`SettingsService` caches them and refreshes on write:

| Key | Meaning | Default |
|---|---|---|
| `loan.periodDays.UG` / `.PG` / `.FACULTY` | Loan length per tier | 14 / 21 / 30 |
| `loan.maxActive.UG` / `.PG` / `.FACULTY` | Concurrent loans per tier | 3 / 5 / 8 |
| `loan.maxRenewals` | Renewals per loan | 2 |
| `fine.graceDays` | Free days before a fine starts | 2 |
| `fine.perDay` | Charge per overdue day | 5.00 |
| `fine.maxPerLoan` | Cap per loan | 500.00 |
| `fine.blockThreshold` | Unpaid total that blocks borrowing | 100.00 |
| `reservation.holdHours` | Hold window once a copy is ready | 24 |
| `risk.mediumThreshold` / `risk.highThreshold` | Risk band cut-offs | 0.33 / 0.66 |
| `forecast.windowMonths` | Moving-average window | 3 |
| `membership.defaultExpiryMonths` | New membership length | 12 |

---

## Assumptions and limitations

**Assumptions (state these in the report):**
1. Only students borrow. Librarian/admin accounts exist to operate the library, and loans reference a member profile,
   not a user, so staff can never accidentally be a borrower.
2. A review requires a **returned** loan of that title — this is what stops drive-by ratings.
3. Fines are assessed at return. The UI shows the amount accruing live for open loans, but the row is written only
   when the copy comes back.
4. Students may borrow for themselves; staff may borrow for anyone. Returns are staff-only (a physical copy must be
   handed over).
5. ZXing is used for QR codes (accession labels and member cards). It is the one dependency beyond the brief's list and
   was chosen because QR generation cannot reasonably be hand-rolled.
6. The `h2` profile exists purely so the project runs without MySQL or Docker; MySQL + Flyway is the real deployment.
7. Currency is shown as ₹ in the UI; all amounts are plain decimals in the database.

**Known limitations (all deliberate, none hidden):**
- Smart search pre-filters candidates in SQL by token `LIKE` and ranks up to 500 rows in Java. The MySQL `FULLTEXT`
  index is created but unused; the documented upgrade is to let `MATCH … AGAINST` supply relevance and keep the Java
  layer for synonyms and explanation.
- Risk coefficients are a documented prior, not fitted to real outcomes. Loans store `risk_score`, so fitting is a
  later, offline exercise.
- Recommendation co-borrow signal is sparse in a small library; that is exactly why content similarity carries 65%.
- PDF export is not implemented (CSV covers the requirement; a PDF library would be an unrequested dependency).
- Refresh tokens are stateless JWTs with a 7-day expiry — no server-side revocation list.
- Email falls back to console logging when `MAIL_ENABLED=false`, which is the default for a demo.
- Docker images were not built in the development environment used to write this project (no Docker daemon there), and
  the UI was checked in a browser at desktop and mobile widths but not exhaustively clicked through.

---

## Deliverables checklist

| Brief item | Where |
|---|---|
| Working application, one-command start | `docker-compose.yml`, this README |
| Source code (backend + frontend) | `backend/`, `frontend/` |
| README with setup, demo accounts, architecture, assumptions | this file |
| ER diagram | [docs/er-diagram.md](docs/er-diagram.md) (Mermaid) |
| Use-case diagram | [docs/use-case-and-sequences.md](docs/use-case-and-sequences.md) |
| Sequence diagrams (issue, return, reserve) | same file |
| Four smart features explained with formulas and validation | [docs/smart-features.md](docs/smart-features.md) |
| Algorithm justification, alternatives, limitations | [docs/report-notes.md](docs/report-notes.md) |
| API collection | [docs/api.http](docs/api.http) + Swagger UI |
| Screenshots | `docs/screenshots/` |
| Unit tests | `backend/src/test/java/` (45 tests) |
| Settings instead of hard-coded constants | `V2__reference_data.sql`, admin Settings screen |

---

*Final year project · Spring Boot · React · MySQL · JUnit · Docker*
