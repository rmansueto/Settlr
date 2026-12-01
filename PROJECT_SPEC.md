# Settlr: Payment Reconciliation Tool for Small Online Sellers

> **Settlr** is a web app that matches a seller's e-wallet or bank statement against their order list and flags missing, duplicate, and mismatched payments.

This file is the single source of truth for the project. Read it fully before writing any code. If something here conflicts with your assumptions, follow this file or ask.

---

## 1. Problem

Small online sellers (Facebook, Instagram, TikTok, Shopee) often take payments through personal GCash, Maya, or bank transfers. At the end of the day they compare a statement against their order list by hand in a spreadsheet. This is slow and error-prone. Common issues:

- A customer says they paid, but the payment is not in the statement.
- A customer paid twice.
- A customer paid the wrong amount.
- A payment arrived that matches no order.
- The sender name differs from the buyer name on the order.

**Goal:** upload two CSV files, get a clear report of what matches and what needs attention, in under a minute.

## 2. Goals and Non-Goals

### Goals (MVP)
1. Upload a **payments CSV** and an **orders CSV**.
2. Map their columns to a standard schema (different sellers use different formats).
3. Run matching and classify every payment and order.
4. Show results in a dashboard with filters and totals.
5. Let the user resolve items with a note and export the exceptions as CSV.
6. Delete uploaded data automatically after a set time.

### Non-Goals (do NOT build these)
- Live connection to GCash, Maya, or any bank API.
- User accounts, payments, or subscriptions.
- Mobile app.
- OCR or PDF parsing.
- Accounting features (taxes, invoices, inventory).

## 2.1 Rules about data

- **Use only fake/synthetic data** in development, demos, tests, and screenshots.
- Never include real customer names, account numbers, or statements.
- Never reference or copy data from any past or current employer.
- Do **not** assume the exact column layout of real GCash or Maya exports. The column-mapping screen exists for this reason.

---

## 3. Tech Stack

| Layer | Choice |
|---|---|
| Frontend | React 18, TypeScript, Vite |
| UI | Tailwind CSS, simple custom components |
| Backend | Java 21, Spring Boot 3.x (Web, Validation, Data JPA) |
| Database | MySQL 8 (H2 in-memory for tests) |
| CSV parsing | Apache Commons CSV or OpenCSV |
| Name similarity | Implement Jaro-Winkler yourself or use a small library (ask before adding) |
| Backend tests | JUnit 5, Mockito, Spring Boot Test |
| Frontend tests | Vitest, React Testing Library |
| API docs | springdoc-openapi (Swagger UI) |
| Build | Maven, npm |
| Hosting | Vercel (frontend), Render or Railway (backend + DB) |

Ask before adding any dependency not listed above.

## 4. Repository Structure

```
settlr/
├── README.md
├── PROJECT_SPEC.md          # this file
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/settlr/
│       │   ├── SettlrApplication.java
│       │   ├── config/          # CORS, scheduling, OpenAPI
│       │   ├── controller/      # REST controllers
│       │   ├── dto/             # request/response records
│       │   ├── entity/          # JPA entities
│       │   ├── repository/      # Spring Data repositories
│       │   ├── service/         # business logic
│       │   ├── matching/        # matching engine (pure Java, no Spring deps)
│       │   ├── csv/             # CSV parsing and column mapping
│       │   └── exception/       # custom exceptions + handler
│       └── test/java/com/settlr/ # mirrors main structure
├── frontend/
│   ├── package.json
│   └── src/
│       ├── api/             # typed API client
│       ├── components/
│       ├── pages/           # Upload, Mapping, Results, Privacy
│       ├── types/           # shared TypeScript types
│       └── utils/
└── tools/
    └── generate-fake-data/  # script that creates synthetic CSVs + ground truth
```

Keep the **matching engine** in its own package with no Spring dependencies so it is easy to unit test.

---

## 5. Standard Schema

All uploaded files are converted to these shapes.

### Payment
| Field | Type | Required | Notes |
|---|---|---|---|
| `paymentDate` | datetime | yes | Parse several formats; store as UTC |
| `amount` | integer (centavos) | yes | Never use `double` for money |
| `reference` | string | no | Transaction/reference number |
| `senderName` | string | no | |
| `channel` | string | no | e.g. "GCash", "Maya", "Bank" (free text) |

### Order
| Field | Type | Required | Notes |
|---|---|---|---|
| `orderId` | string | yes | |
| `orderDate` | datetime | yes | |
| `amount` | integer (centavos) | yes | |
| `buyerName` | string | no | |
| `expectedReference` | string | no | If the seller records a reference |

### Money rule
Store and compute all money as **integer centavos** (or `BigDecimal` with scale 2). Convert only at the edges (CSV in, UI out). Strip currency symbols and thousands separators (`₱1,250.00` becomes `125000`).

---

## 6. Data Model (MySQL)

```
reconciliation_session
  id (UUID, PK), created_at, expires_at, status (PROCESSING|DONE|FAILED),
  payment_count, order_count

payment
  id (PK), session_id (FK), row_number, payment_date, amount_centavos,
  reference, sender_name, channel

order_record
  id (PK), session_id (FK), row_number, order_id, order_date, amount_centavos,
  buyer_name, expected_reference

match_result
  id (PK), session_id (FK),
  payment_id (FK, nullable), order_record_id (FK, nullable),
  status (MATCHED|NEEDS_REVIEW|AMOUNT_MISMATCH|DUPLICATE_PAYMENT|UNPAID_ORDER|UNKNOWN_PAYMENT),
  confidence (0.00 to 1.00), reason (text),
  resolved (boolean), resolution_note (text, nullable)
```

Add indexes on `session_id` for every table. Use Flyway or Liquibase for migrations (ask which before adding).

---

## 7. Matching Engine

Package: `com.settlr.matching`. Pure Java. Input: lists of `Payment` and `Order`. Output: list of `MatchResult`.

### 7.1 Normalization
- **Names:** lowercase, remove accents and punctuation, collapse spaces, sort tokens alphabetically ("Dela Cruz, Juan" and "Juan Dela Cruz" must compare as equal). Remove common noise words such as "mr", "mrs", "ms".
- **References:** uppercase, remove spaces and dashes.
- **Dates:** compare by timestamp difference, not by string.

### 7.2 Configurable settings (with defaults)
```
dateWindowDays        = 3      # payment may arrive 0 to N days after the order date
amountToleranceCentavos = 0    # exact by default
nameMatchThreshold    = 0.85   # Jaro-Winkler on normalized names
nameReviewThreshold   = 0.60
duplicateWindowHours  = 24
```

### 7.3 Passes (run in this order)

1. **Duplicate detection (payments only):** payments with the same normalized reference + amount + sender within `duplicateWindowHours` are duplicates. Keep the earliest as the candidate for matching; mark the others `DUPLICATE_PAYMENT`.
2. **Reference match:** payment.reference == order.expectedReference (normalized) AND amount equal. Status `MATCHED`, confidence `1.00`.
3. **Strong match:** amount equal AND payment date inside the window AND name similarity >= `nameMatchThreshold`. Status `MATCHED`, confidence = name similarity (cap 0.95).
4. **Weak match:** amount equal AND inside the window AND name similarity between review and match thresholds (or one name missing). Status `NEEDS_REVIEW`, confidence 0.50 to 0.75.
5. **Amount mismatch:** reference matches OR name similarity >= `nameMatchThreshold`, inside the window, but the amount differs. Status `AMOUNT_MISMATCH`. The reason text must state the difference (e.g. "Underpaid by ₱50.00").
6. **Leftovers:** orders with no payment become `UNPAID_ORDER`. Payments with no order become `UNKNOWN_PAYMENT`.

### 7.4 Assignment rules
- One payment maps to at most one order and vice versa.
- When several candidates exist for one item, score all pairs and assign the **highest score first** (greedy). Ties are broken by smaller date difference.
- Every payment and every order must appear in the results exactly once.
- Every result must have a human-readable `reason`.

### 7.5 Must-test cases
- Exact reference match.
- Same name written differently ("Juan Dela Cruz" vs "Dela Cruz, Juan").
- Typo in a name ("Maria Santos" vs "Maria Sntos").
- Two orders with the same amount from different buyers on the same day.
- Same buyer, two orders, same amount, two payments.
- Duplicate payment (same reference sent twice).
- Underpayment and overpayment.
- Payment outside the date window.
- Missing sender name or missing reference.
- Empty files and files with only a header row.

---

## 8. REST API

Base path `/api`. JSON in and out, except uploads and the CSV export. Validate every input. Return a consistent error shape: `{ "error": "CODE", "message": "..." }`.

| Method | Path | Purpose |
|---|---|---|
| POST | `/uploads/preview` | Multipart CSV. Returns detected headers and the first 5 rows so the UI can show the mapping screen. |
| POST | `/reconciliations` | Multipart: `payments`, `orders`, plus `mapping` (JSON) and optional `settings` (JSON). Creates a session, runs matching, returns the session id. |
| GET | `/reconciliations/{id}` | Session info and summary counts and totals. |
| GET | `/reconciliations/{id}/results?status=&page=&size=` | Paged results, filterable by status. |
| PATCH | `/results/{id}` | Mark resolved and add a note. |
| GET | `/reconciliations/{id}/export` | CSV of unresolved exceptions. |
| DELETE | `/reconciliations/{id}` | Delete the session and all of its data immediately. |

### Upload limits
- Max file size: 2 MB per file. Max 5,000 rows per file.
- Accept only `.csv` (check content, not just the extension). Reject others with HTTP 400.
- Handle UTF-8 with or without BOM. Handle both `,` and `;` delimiters.

---

## 9. Frontend

Pages (React Router):

1. **Upload:** two drop zones (payments, orders), with a "try with sample data" button.
2. **Column mapping:** for each file, dropdowns that map the file's headers to the standard fields. Preview the first rows. Remember valid guesses (auto-suggest by header name).
3. **Results dashboard:**
   - Summary cards: total payments, total orders, matched, needs attention, expected vs. received amount.
   - Tabs or filters by status.
   - Table with sorting, showing payment and order side by side with the reason.
   - Button to mark an item resolved with a note.
   - Export exceptions CSV.
4. **Privacy page:** plain-language statement of what is stored and for how long.

UI requirements: responsive (works on a phone), accessible labels, loading and error states for every request, empty states, and no layout breaks with long names.

---

## 10. Privacy and Security

- Sessions expire after **24 hours** (configurable). A scheduled job (`@Scheduled`) deletes expired sessions and all child rows.
- A "Delete my data now" button calls `DELETE /reconciliations/{id}`.
- Session ids are random UUIDs. Anyone with the link can view, so do not expose a list of sessions.
- Do not log row contents, names, or amounts. Log only counts and ids.
- Sanitize CSV output to prevent **CSV injection**: prefix cells starting with `=`, `+`, `-`, `@` with a single quote on export.
- Escape all rendered values in the UI (no `dangerouslySetInnerHTML`).
- Add rate limiting on upload endpoints (simple in-memory limiter is fine for the MVP).
- Configure CORS to allow only the deployed frontend origin.
- Keep secrets in environment variables. Never commit them.

---

## 11. Fake Data Generator (`tools/generate-fake-data`)

Write a small script (Python or Java) that generates, with a fixed random seed:

- `orders.csv` with about 300 rows.
- `payments.csv` with about 300 rows.
- `ground_truth.csv` listing the expected status for every row.

Inject these cases deliberately:

- About 70% clean matches (reference present).
- About 10% matches with no reference (name + amount + date only).
- Name variations and typos.
- 5% duplicate payments.
- 5% underpaid or overpaid.
- 5% unpaid orders.
- 5% unknown payments.
- A few payments outside the date window.

Use obviously fake Filipino-style names. The generator's output is used for demos, screenshots, and an **accuracy test** (see section 12).

---

## 12. Testing Requirements

- Unit tests for the matching engine covering every case in section 7.5.
- Unit tests for CSV parsing (BOM, delimiters, quoted commas, currency formats, bad dates).
- Controller tests for each endpoint (success, validation errors, not found).
- **Accuracy test:** run the engine on the generated dataset and assert at least **95%** of rows get the status in `ground_truth.csv`. Print a confusion summary on failure.
- Frontend tests for the mapping screen and the results table filtering.
- Target: backend line coverage of at least 80% in `matching` and `csv` packages.

---

## 13. Build Order (work through in sequence)

Complete and test each step before moving on. Check boxes as you go.

### Milestone 1: Foundation
- [x] Create repo structure, `.gitignore`, and README skeleton.
- [x] Spring Boot app starts and connects to H2/MySQL.
- [x] Vite + React + TypeScript + Tailwind app starts.
- [x] CI workflow (GitHub Actions) runs backend and frontend tests.

### Milestone 2: Data and matching engine
- [ ] Build the fake data generator and commit sample CSVs.
- [ ] Domain classes, money handling, name and reference normalization.
- [ ] Matching passes 1 to 6 with unit tests.
- [ ] Accuracy test passes at >= 95%.

### Milestone 3: Backend API
- [ ] CSV parsing and column mapping.
- [ ] Entities, repositories, migrations.
- [ ] Endpoints in section 8 with validation and error handling.
- [ ] Scheduled cleanup job.
- [ ] Swagger UI available.

### Milestone 4: Frontend
- [ ] Upload page and API client.
- [ ] Column mapping page.
- [ ] Results dashboard, filters, resolve flow, export.
- [ ] Privacy page, loading and error states, responsive layout.

### Milestone 5: Ship
- [ ] Deploy backend, database, and frontend.
- [ ] README with screenshots (fake data only), architecture diagram, setup steps, and a "limitations" section.
- [ ] Record a 60-second demo GIF.
- [ ] Add the project to the portfolio and resume.

---

## 14. Coding Conventions

- Java: records for DTOs, constructor injection, no business logic in controllers, small methods, meaningful names, Javadoc only where the "why" is not obvious.
- TypeScript: `strict` mode on, no `any`, typed API responses, small components.
- Commit messages: Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `chore:`). Small, focused commits.
- Branch per milestone (`feat/m2-matching-engine`), merge via pull request even when working alone.
- Format with the standard formatter (Spotless or Google Java Format; Prettier for the frontend).

## 15. Instructions for the AI Coding Agent

1. Read this whole file first. Summarize your plan before writing code.
2. Work one milestone at a time. Do not jump ahead.
3. **Write tests first** for the matching engine and CSV parsing.
4. Run the tests after every change and show the results.
5. Do not add libraries outside section 3 without asking.
6. Do not build anything in the Non-Goals list.
7. Do not invent real-world file formats. Use column mapping.
8. If a requirement is ambiguous, ask a short question instead of guessing.
9. After each milestone, update the checklist in section 13 and summarize what changed and what to review.
10. Explain non-obvious design decisions in short comments or the README so the developer can discuss them in interviews.

## 16. Definition of Done

- All MVP goals work end to end on the fake dataset.
- Accuracy test passes at >= 95%.
- No real or personal data anywhere in the repo.
- App is deployed with a public link.
- README explains the problem, how matching works, limitations, and how to run it locally.
- You can explain the matching algorithm, why money is stored in centavos, and how sessions are deleted.

## 17. Known Limitations (put these in the README)

- Matching depends on the quality of the seller's records.
- Name matching is approximate and can mislabel similar names. Uncertain cases go to `NEEDS_REVIEW` instead of being forced.
- Works with CSV only. Statement formats vary, so users must map columns.
- Not financial or accounting advice.
