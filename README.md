# Settlr

**Settlr** is a payment reconciliation web application for small online sellers. Upload an e-wallet or bank statement CSV and an orders CSV, map their columns to a standard schema, and automatically flag matched payments, duplicates, amount mismatches, unpaid orders, and unknown payments.

> **Status:** Implementation complete through Milestone 4; deployment configs and documentation added for Milestone 5. See [PROJECT_SPEC.md](PROJECT_SPEC.md) for the specification and remaining release checklist (cloud deployment, screenshots/GIF, portfolio).

## The Problem

Small online sellers (Facebook, Instagram, TikTok, Shopee) often collect payments via personal GCash, Maya, or bank transfers and reconcile statements against orders by hand in a spreadsheet. Settlr replaces that manual check with a fast CSV workflow: upload two files, map columns, review exceptions, resolve items with notes, and export unresolved exceptions.

## Architecture

```mermaid
flowchart LR
    UI["React 18 + TypeScript + Tailwind<br/>(Upload / Mapping / Results / Privacy)"] -->|"Multipart CSV + JSON"| API["Spring Boot 3 REST API<br/>(Rate Limiter + Validation)"]
    API --> CSV["CsvParser<br/>(Apache Commons CSV, BOM, ,/;)"]
    API --> Engine["MatchingEngine (Pure Java)<br/>6-Pass Greedy + Jaro-Winkler"]
    API --> DB["MySQL 8 / H2<br/>(Flyway Migrations)"]
    Cleanup["@Scheduled SessionCleanupJob<br/>(Purges sessions > 24h)"] --> DB
```

### Key Design Decisions

- **Integer centavos for money:** All amounts are parsed and stored as `long` centavos (`₱1,250.00` -> `125000`), avoiding IEEE-754 floating-point rounding drift. Formatting happens only at CSV/UI boundaries.
- **6-pass pure-Java matching engine (`com.settlr.matching`):**
  1. **Duplicate detection:** Payments with the same non-empty normalized reference, amount, and normalized sender within `duplicateWindowHours` (default `24`) keep the earliest payment and mark later ones `DUPLICATE_PAYMENT`.
  2. **Reference match:** Exact normalized reference + equal amount -> `MATCHED` (`1.00`).
  3. **Strong match:** Equal amount + within `dateWindowDays` (default `0` to `3` days after order) + Jaro-Winkler name similarity `>= 0.85` -> `MATCHED` (capped at `0.95`).
  4. **Weak match:** Equal amount + within window + similarity `0.60`–`0.85` (or missing name) -> `NEEDS_REVIEW` (`0.50`–`0.75`).
  5. **Amount mismatch:** Matching reference or strong name similarity within window, but differing amount -> `AMOUNT_MISMATCH` with readable difference (e.g. `Underpaid by ₱50.00`).
  6. **Leftovers:** Unmatched orders become `UNPAID_ORDER`; unmatched payments become `UNKNOWN_PAYMENT`.
  - Ties in greedy 1-to-1 assignment are broken by smaller timestamp difference.
- **Privacy & automatic deletion:** Sessions use random UUIDs (no session listing endpoint), logs record only session IDs and row counts (never names or amounts), exported CSVs prefix `=`, `+`, `-`, `@` cells with `'` against CSV injection, and `@Scheduled` cleanup purges expired sessions after 24 hours (or immediately via `DELETE /api/reconciliations/{id}`).

## Tech Stack

- **Frontend:** React 18, TypeScript (`strict`), Vite, Tailwind CSS, React Router, Vitest + React Testing Library, Prettier
- **Backend:** Java 21, Spring Boot 3.4, Spring Web, Validation, Data JPA, Flyway, Apache Commons CSV, springdoc-openapi (Swagger UI), Spotless (Google Java Format), JUnit 5
- **Database:** MySQL 8 (production/local), H2 in-memory (tests & `h2` local profile)

## Local Setup

### Prerequisites

- Java 21 & Maven 3.9+
- Node.js 20+ & npm
- MySQL 8 (optional for local dev; use the `h2` profile for zero-setup startup)

### 1. Backend

Quick start with H2 in-memory database:

```bash
cd backend
mvn test
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

Or with MySQL 8 (see `.env.example` for environment variables):

```bash
cd backend
DB_URL="jdbc:mysql://localhost:3306/settlr?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC" \
DB_USERNAME="settlr" \
DB_PASSWORD="changeme" \
mvn spring-boot:run
```

Swagger UI is available at `http://localhost:8080/swagger-ui.html`.

### 2. Frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Click **Try with sample data** to test with the synthetic dataset immediately.

### 3. Synthetic Data Generator

```bash
java tools/generate-fake-data/GenerateFakeData.java
```

Generates deterministic `orders.csv`, `payments.csv`, and `ground_truth.csv` using fake Filipino-style names in `tools/generate-fake-data/sample-data/`.

## Deployment

- **Backend & Database (Render or Railway):** Build using [backend/Dockerfile](backend/Dockerfile). Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `FRONTEND_ORIGIN`, `SESSION_TTL_HOURS=24`, and `PORT=8080`.
- **Frontend (Vercel):** Set root directory to `frontend`, build command `npm run build`, output directory `dist`, and environment variable `VITE_API_BASE_URL` pointing to your deployed backend `/api` URL. [frontend/vercel.json](frontend/vercel.json) handles SPA route rewrites.

## Demo & Screenshots

> Add screenshots and a 60-second demo GIF here using only the synthetic sample dataset (`Try with sample data`).

## Known Limitations

- Matching depends on the quality of the seller's records.
- Name matching is approximate and can mislabel similar names. Uncertain cases go to `NEEDS_REVIEW` instead of being forced.
- Works with CSV only. Statement formats vary, so users must map columns.
- Not financial or accounting advice.
