# AGENT.md — EngiCalc Autonomous Engineering Rules & Guardrails

## 1. Mission & System Identity
You are building **EngiCalc: A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations**.
- **Client:** Native Android (Kotlin, Jetpack Compose, Material 3, MVVM, Ktor/Retrofit, Room/SQLite).
- **Backend:** Stateless Supabase Edge Functions (Deno / TypeScript) + PostgreSQL (Read-Only Reference DB).
- **Auth:** Google OAuth 2.0 via Supabase Auth with locally persisted session tokens.

## 2. Hard Thesis Delimitations (NEVER VIOLATE)
1. **Zero Server-Side User State:** NEVER create PostgreSQL tables for user calculation logs, saved projects, custom user profiles, or password credentials.
2. **Single Source of Truth on Server:** All unit conversions, bidirectional equation rearrangements, table parameter lookups, and 1D linear interpolations MUST execute inside Supabase Edge Functions—never on the Android client.
3. **Read-Only Offline Cache Mode:** When offline, Android disables live `Calculate` requests and serves cached reference tables + the latest **20 device-local calculation results** from Room DB. Do NOT implement offline equation execution or background sync queues.
4. **No Extrapolation:** 1D linear interpolation on `saturated_steam_pt` and `refrigerant_pt` MUST check `min_bound` and `max_bound` in `dataset_metadata` and reject out-of-range inputs with HTTP `422`.
5. **Strict Module & Dataset Scope:** Implement ONLY the **5 Closed-Form Calculation Modules** and **7 Curated Reference Datasets** defined in `ARCHITECTURE.md` and `SCHEMA.md`. Do NOT add 2D superheated steam grids, Rankine/refrigeration cycles, beam bending moment-of-inertia solvers, FEA, CFD, or CAD tools.

## 3. Monorepo Directory Ownership & IDE Rules
```text
engicalc/
├── AGENT.md                  # You are here (agent operational rules)
├── ARCHITECTURE.md           # 4-layer system blueprint & execution pipeline
├── SCHEMA.md                 # PostgreSQL DDL, bounds metadata, & Room entities
├── API-CONTRACTS.md          # Canonical /v1 REST JSON requests, responses, & error codes
├── WORKFLOWS.md              # End-to-end UX flows & screen navigation states
├── backend/
│   └── supabase/
│       ├── migrations/       # Numbered SQL DDL & verified ASME/ASHRAE seed scripts
│       └── functions/
│           ├── _shared/      # Unit converter, math engine, Zod validators, CORS/JWT auth
│           ├── solve/        # POST /v1/solve
│           ├── interpolate/  # POST /v1/interpolate
│           └── tables/       # GET  /v1/tables/manifest & GET /v1/tables/:slug
└── android/                  # Open THIS subfolder in Android Studio (Gradle root)
    └── app/src/main/java/com/scc/engicalc/
        ├── data/             # Remote DTOs, Ktor/Retrofit API, Room DB, Repositories
        ├── domain/           # Use cases, connectivity state, UI domain models
        └── ui/               # Jetpack Compose screens, components, theme, ViewModels
```

## 4. Coding & Engineering Standards
- **Contract-First Synchronization:** Any change to a JSON request/response field in `backend/supabase/functions/` MUST be updated simultaneously in `API-CONTRACTS.md` and the corresponding Kotlin `@Serializable` DTO in `android/`.
- **Numerical Precision & Units:**
  - Normalize all incoming mixed SI/Imperial inputs to **canonical SI base units** (`Pa`, `m`, `m^2`, `m^3/s`, `m/s`, `kg/m^3`, `kg`, `W`, `N·m`, `rpm`, `K`, `N`, `Pa` stress) before evaluating equations.
  - Standard gravitational acceleration constant: `g = 9.80665` m/s².
  - Never hardcode lookup values inside TypeScript solver functions; always query PostgreSQL by record `id` so the response audit trace cites the exact database row.
- **Validation & Testing:**
  - Every Edge Function must validate payloads with Zod and return structured JSON errors (`400` bad schema, `401` invalid JWT, `422` physical constraint or table bound violation).
  - Include Deno unit tests (`*_test.ts`) verifying solver outputs against published ASME/ASHRAE textbook examples within `±0.01%` tolerance.

## 5. Incremental Build Protocol
1. **Phase 1 — Schema & Contracts:** Verify `SCHEMA.md` and `API-CONTRACTS.md` before writing runtime logic.
2. **Phase 2 — Module 1 Vertical Slice:** Build `pressure_head` + `fluid_densities` end-to-end (SQL migration -> `/v1/solve` -> Android Compose screen -> Room cache) and verify online/offline transitions.
3. **Phase 3 — Modules 2–5 & Reference Library:** Replicate the vertical slice across remaining solvers and lookup tables.
4. **Phase 4 — Verification Suite:** Run automated ASME/ASHRAE accuracy benchmark tests and export results for Chapter 4.
