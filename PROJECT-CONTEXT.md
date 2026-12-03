# Project Context — EngiCalc

## Overview
**EngiCalc: A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations**

A native Android application (Kotlin, Jetpack Compose, Material 3, MVVM, Room/SQLite, Ktor) backed by stateless Supabase Edge Functions (Deno/TypeScript) + PostgreSQL read-only reference database. Google OAuth 2.0 via Supabase Auth with locally persisted session tokens.

## Source Location
- **Workspace:** `C:\Users\Adrian Carl Caerlang\Workspace\EngiCalc\`
- **KOS Link:** `C:\Users\Adrian Carl Caerlang\KOS Command Center\02 - Projects\Active\EngiCalc\`
- **Git:** Initialized on `main` branch (no feature branches yet)

## Technology Stack

| Layer | Technology |
|-------|------------|
| **Android Client** | Kotlin, Jetpack Compose, Material 3, MVVM, Room (SQLite), Ktor/Retrofit, Hilt DI |
| **Backend** | Supabase Edge Functions (Deno/TypeScript), PostgreSQL (read-only reference) |
| **Auth** | Supabase Auth — Google OAuth 2.0, JWT verification |
| **Build** | Gradle (Kotlin DSL) |
| **Testing** | Deno test (backend), JUnit/Compose test (Android) |

## Monorepo Structure
```
engicalc/
├── AGENT.md                 # Agent operational rules & thesis delimitations
├── ARCHITECTURE.md          # 4-layer system blueprint & execution pipeline
├── SCHEMA.md                # PostgreSQL DDL, bounds metadata, & Room entities
├── API-CONTRACTS.md         # Canonical /v1 REST JSON requests, responses, & error codes
├── WORKFLOWS.md             # End-to-end UX flows & screen navigation states
├── handoff.md               # Project handoff (this project's current state)
├── backend/
│   └── supabase/
│       ├── migrations/      # 001_initial_schema.sql, 002_seed_standards.sql
│       └── functions/
│           ├── _shared/     # auth.ts, errors.ts, units.ts, units_test.ts
│           ├── solve/       # handler.ts, pressure_head.ts, pressure_head_test.ts
│           ├── interpolate/ # index.ts (stub — NOT YET IMPLEMENTED)
│           └── tables/      # handler.ts, tables_test.ts
└── android/                 # Gradle root (open in Android Studio)
    └── app/src/main/java/com/scc/engicalc/
        ├── data/            # EngiCalcRepositoryImpl, local (Room), remote (Ktor)
        ├── domain/          # EngiCalcRepository interface, NetworkObserver
        └── ui/              # Compose screens: auth, components, history, home, reference, solver, theme
```

## Core Architecture: 4-Layer Decoupled System

```
Layer 1: Native Android Client (Kotlin)
  - Jetpack Compose UI (5 Solver Screens, Reference Library, Unit Spinners)
  - NetworkObserver (ConnectivityManager, Online/Offline StateFlow)
  - Room Local DB (CachedTablesEntity, LocalCalcLogEntity capped at 20)

Layer 2: API & Auth Gateway (Supabase)
  - Supabase Auth (Google OAuth 2.0 JWT Verification)
  - REST Edge Functions: POST /v1/solve, POST /v1/interpolate, GET /v1/tables/manifest, GET /v1/tables/:slug

Layer 3: Deterministic Computation Engine (TypeScript)
  1. Zod Schema & Physical Guardrail Validation
  2. Mixed SI/Imperial Normalization → Canonical SI Base Units
  3. Relational Table Parameter Injection / Bounded 1D Linear Interpolation
  4. Closed-Form Bidirectional Algebraic Evaluation
  5. Output Denormalization + Engineering Audit Trace Assembly

Layer 4: Single Source of Truth (PostgreSQL)
  - dataset_metadata (slug, version, source_standard, min_bound, max_bound)
  - 8 Lookup Tables: fluid_densities, asme_pipe_schedules, saturated_steam_pt, refrigerant_pt,
    belt_bearing_tolerances, material_yield_strengths, fastener_torques, duct_friction
  - Zero user tables = Stateless Backend (RLS: SELECT only for authenticated)
```

## Five Closed-Form Calculation Modules (11 Sub-Formulas)

| Module | Sub-Formulas | Linked Reference Table |
|--------|--------------|------------------------|
| `pressure_head` | `unit_scale`, `static_head` (P = ρ·g·h) | `fluid_densities` |
| `flow_velocity` | `continuity` (Q = A·v) | `asme_pipe_schedules` |
| `power_torque_rpm` | `shaft_power`, `belt_sheave_ratio` | `belt_bearing_tolerances` (ref) |
| `heat_transfer` | `temp_scale`, `sensible_heat`, `conduction_1d`, `convection_1d` | `saturated_steam_pt` / `refrigerant_pt` (T_sat) |
| `axial_stress_fos` | `axial_stress`, `factor_of_safety` | `material_yield_strengths` |

*Note:* `fastener_torques` and `duct_friction` are standalone lookup tables (no dedicated solvers).

## Hard Thesis Delimitations (Non-Negotiable)

1. **Zero Server-Side User State** — No PostgreSQL tables for user logs, saved projects, custom profiles, or passwords.
2. **Single Source of Truth on Server** — All unit conversions, equation rearrangements, table lookups, and 1D interpolations execute in Supabase Edge Functions only.
3. **Read-Only Offline Cache Mode** — Offline: disable live `Calculate`, serve cached reference tables + latest 20 local calculations from Room. No offline equation execution or background sync queues.
4. **No Extrapolation** — 1D interpolation on `saturated_steam_pt` / `refrigerant_pt` must check `min_bound`/`max_bound` in `dataset_metadata` and reject out-of-range with HTTP 422.
5. **Strict Module & Dataset Scope** — Only the 5 modules and 7 datasets defined. No 2D tables, cycles, FEA, CFD, CAD.

## Current Implementation Status (as of handoff.md)

### Backend
- ✅ `POST /v1/solve` — `pressure_head` module complete (unit_scale + static_head with Zod validation, unit normalization, fluid_densities lookup, audit trace)
- ⏳ `POST /v1/interpolate` — **NOT IMPLEMENTED** (stub only)
- ✅ `GET /v1/tables/manifest` — Returns all `dataset_metadata` rows
- ✅ `GET /v1/tables/:slug` — All 8 tables with `?unit_system=si|imperial` conversion
- ✅ Shared: `auth.ts`, `units.ts` (13 dimensions, exact factors, temp affine), `errors.ts`
- ✅ Migrations: `001_initial_schema.sql` (DDL + RLS), `002_seed_standards.sql` (verified ASME/ASHRAE data)

### Android
- ✅ Scaffold: Hilt Application, Compose Navigation, NetworkObserver (StateFlow isOnline)
- ✅ Room Entities: `CachedReferenceTableEntity`, `LocalCalculationLogEntity` (ring buffer 20)
- ✅ UI Screens Scaffolded: SignIn, HomeDashboard, PressureHeadScreen + ViewModel, ReferenceLibrary, RecentCalculationsDrawer, StatusTopBar, Unit Spinners
- ⏳ `EngiCalcRepositoryImpl` — Partial (Ktor client setup, remote DTOs; solve/interpolate/tables stubs)
- ⏳ Modules 2–5 solver screens, Interpolation screen, Reference Library polish, Offline banner integration

## Key Documentation Files (Source of Truth)
- `AGENT.md` — Autonomous engineering rules & guardrails
- `ARCHITECTURE.md` — 4-layer topology, 5 modules, 11 sub-formulas, 5-stage pipeline
- `SCHEMA.md` — PostgreSQL DDL (10 tables), RLS policies, Room entities
- `API-CONTRACTS.md` — `/v1/solve`, `/v1/interpolate`, `/v1/tables/*` JSON schemas, error codes
- `WORKFLOWS.md` — Navigation graph, 4 core flows (Launch/Sync, Lookup-to-Solve, Interpolation, Offline)
- `handoff.md` — Current project state & next actions (in workspace root)

## Supabase Project
- **URL:** https://uozygqewldlcxngmwosr.supabase.co
- **Project Ref:** uozygqewldlcxngmwosr
- **Status:** Not yet provisioned (migrations ready to apply)

## Next Major Milestones
1. Provision Supabase project, apply migrations, deploy Edge Functions
2. Implement `/v1/interpolate` (bounded 1D linear, bound checks, exact hit detection)
3. Complete Android `EngiCalcRepositoryImpl` with real Ktor calls + cache sync
4. Build Module 1 vertical slice end-to-end (Pressure Head → live solve → Room log → offline guard)
5. Replicate vertical slice across Modules 2–5 and Reference Library
6. Verification Suite: ASME/ASHRAE accuracy benchmarks (±0.01% tolerance)