# Settlr

**Settlr** is a payment reconciliation web application for small online sellers. Upload an e-wallet or bank statement CSV and an orders CSV, map their columns to a standard schema, and automatically flag matched payments, duplicates, amount mismatches, unpaid orders, and unknown payments.

> **Status:** Milestone 4 (Frontend) complete. Next up: Milestone 5 (Ship — deployment & final docs). See [PROJECT_SPEC.md](PROJECT_SPEC.md) for the full specification and roadmap.

## Tech Stack

- **Frontend:** React 18, TypeScript, Vite, Tailwind CSS, Vitest + React Testing Library
- **Backend:** Java 21, Spring Boot 3.x (Web, Validation, Data JPA), Flyway, Apache Commons CSV, springdoc-openapi, Spotless
- **Database:** MySQL 8 (production/local), H2 in-memory (tests & quick local dev)

## Repository Structure

```text
settlr/
├── README.md
├── PROJECT_SPEC.md
├── .github/workflows/ci.yml
├── backend/                 # Spring Boot 3 API & pure-Java matching engine
├── frontend/                # React + TypeScript + Vite web UI
└── tools/generate-fake-data/# Synthetic CSV + ground truth generator
```

## Local Setup

### Prerequisites
- Java 21 & Maven 3.9+
- Node.js 20+ & npm
- MySQL 8 (optional for local dev; H2 profile is available for quick startup and tests)

### Backend
```bash
cd backend
mvn test
mvn spring-boot:run -Dspring-boot.run.profiles=h2
```

### Frontend
```bash
cd frontend
npm install
npm run dev
```

## Known Limitations

- Matching depends on the quality of the seller's records.
- Name matching is approximate and can mislabel similar names. Uncertain cases go to `NEEDS_REVIEW` instead of being forced.
- Works with CSV only. Statement formats vary, so users must map columns.
- Not financial or accounting advice.
