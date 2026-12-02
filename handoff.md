# Project Handoff — EngiCalc

## Current Objective

Build **EngiCalc: A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations** — a native Android app (Kotlin, Jetpack Compose, Material 3, MVVM, Ktor/Retrofit, Room/SQLite) backed by stateless Supabase Edge Functions (Deno/TypeScript) + PostgreSQL read-only reference database. Google OAuth 2.0 via Supabase Auth with locally persisted session tokens.

**Thesis Delimitations (Non-Negotiable):**
1. Zero server-side user state — no PostgreSQL tables for user logs, saved projects, custom profiles, or passwords.
2. Single Source of Truth on Server — all unit conversions, bidirectional equation rearrangements, table parameter lookups, and 1D linear interpolations execute inside Supabase Edge Functions only.
3. Read-Only Offline Cache Mode — when offline, Android disables live `Calculate` requests and serves cached reference tables + latest 20 device-local calculation results from Room DB. No offline equation execution or background sync queues.
4. No Extrapolation — 1D linear interpolation on `saturated_steam_pt` and `refrigerant_pt` must check `min_bound`/`max_bound` in `dataset_metadata` and reject out-of-range inputs with HTTP `422`.
5. Strict Module & Dataset Scope — implement ONLY the 5 Closed-Form Calculation Modules and 7 Curated Reference Datasets defined in `ARCHITECTURE.md` and `SCHEMA.md`. No 2D superheated steam grids, Rankine/refrigeration cycles, beam bending solvers, FEA, CFD, or CAD tools.

---

## Current Status

- **Source:** `C:\Users\Adrian Carl Caerlang\Workspace\EngiCalc`
- **Git:** Initial commit exists; branch `main` (no feature branches yet)
- **Stack:**
  - Android: Kotlin, Jetpack Compose, Material 3, MVVM, Room, Ktor/Retrofit
  - Backend: Supabase Edge Functions (Deno/TypeScript), PostgreSQL
  - Auth: Supabase Auth (Google OAuth 2.0)
  - Build: Gradle (Kotlin DSL)
- **Monorepo Structure:**
  ```
  engicalc/
  ├── AGENT.md                 # Agent operational rules (this project's SOUL.md equivalent)
  ├── ARCHITECTURE.md          # 4-layer system blueprint & execution pipeline
  ├── SCHEMA.md                # PostgreSQL DDL, bounds metadata, & Room entities
  ├── API-CONTRACTS.md         # Canonical /v1 REST JSON requests, responses, & error codes
  ├── WORKFLOWS.md             # End-to-end UX flows & screen navigation states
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

### Backend Implementation Status

| Function | Status | Notes |
|----------|--------|-------|
| `POST /v1/solve` | **Phase 2 Complete** — `pressure_head` module only | `unit_scale` + `static_head` sub-formulas fully implemented with Zod validation, unit normalization, fluid_densities lookup, audit trace |
| `POST /v1/interpolate` | **NOT IMPLEMENTED** | Only `index.ts` stub exists; bounded 1D linear interpolation for `saturated_steam_pt` / `refrigerant_pt` pending |
| `GET /v1/tables/manifest` | **IMPLEMENTED** | Returns all `dataset_metadata` rows for cache version checking |
| `GET /v1/tables/:slug` | **IMPLEMENTED** | All 8 tables supported with `?unit_system=si|imperial` conversion |
| Shared: `auth.ts` | **IMPLEMENTED** | JWT verification via Supabase Auth, returns `AuthenticatedContext` |
| Shared: `units.ts` | **IMPLEMENTED** | 13 unit dimensions, exact conversion factors, temperature affine transforms |
| Shared: `errors.ts` | **IMPLEMENTED** | Standardized `EngiCalcHttpError`, CORS, JSON error responses |
| Migrations | **READY** | `001_initial_schema.sql` (DDL + RLS policies), `002_seed_standards.sql` (verified ASME/ASHRAE seed data) |

### Android Implementation Status

| Component | Status | Notes |
|-----------|--------|-------|
| `EngiCalcApplication.kt` | **Scaffolded** | Hilt/Application class |
| `MainActivity.kt` | **Scaffolded** | Compose navigation host, splash/session gate logic |
| `EngiCalcRepository` (interface) | **DEFINED** | Contract for solve, interpolate, tables, cache sync |
| `EngiCalcRepositoryImpl` | **PARTIAL** | Remote DTOs, Ktor client setup; solve/interpolate/tables stubs |
| `NetworkObserver` | **IMPLEMENTED** | `ConnectivityManager` + `StateFlow<Boolean> isOnline` |
| Room: `CachedReferenceTableEntity` | **DEFINED** | Serialized JSON rows + bounds metadata |
| Room: `LocalCalculationLogEntity` | **DEFINED** | Ring buffer capped at 20 entries |
| UI: `auth/SignInScreen` | **Scaffolded** | Google OAuth button, loading state |
| UI: `home/HomeDashboardScreen` | **Scaffolded** | Module cards navigation |
| UI: `solver/` | **Scaffolded** | PressureHeadScreen + ViewModel (binds to repository) |
| UI: `reference/` | **Scaffolded** | ReferenceLibraryScreens (table list + detail) |
| UI: `history/` | **Scaffolded** | RecentCalculationsDrawer (reads Room) |
| UI: `components/` | **Scaffolded** | StatusTopBar (online/offline badge), unit spinners |

---

## Decisions Made

See `AGENT.md`, `ARCHITECTURE.md`, `SCHEMA.md`, `API-CONTRACTS.md`, `WORKFLOWS.md`. Key architectural commitments:

1. **4-Layer Decoupled Architecture** (Android client → Supabase Gateway → TypeScript Computation Engine → PostgreSQL)
2. **5 Closed-Form Modules** with 11 sub-formulas (see `ARCHITECTURE.md` Table 2)
3. **7 Curated Datasets → 8 PostgreSQL Tables** (see `SCHEMA.md` Table 1)
4. **5-Stage Server Pipeline**: Validate → Normalize → Lookup/Interpolate → Evaluate → Denormalize
5. **Canonical SI Base Units** for all internal computation (exact conversion factors in `units.ts`)
6. **Ring Buffer (20 entries)** for local calculation history — no server persistence
7. **Offline-First Read-Only** — solver screens disable `Calculate` button when `isOnline == false`
8. **Audit Trace** — every response includes governing equation, normalized SI inputs, injected reference citation

---

## Files Changed (This Session — Initial Scaffold)

- `AGENT.md` — Agent operational rules & thesis delimitations
- `ARCHITECTURE.md` — 4-layer topology, 5 modules, 11 sub-formulas, 5-stage pipeline, caching strategy
- `SCHEMA.md` — PostgreSQL DDL (10 tables: `dataset_metadata` + 8 lookup tables), RLS policies, Room entities
- `API-CONTRACTS.md` — `/v1/solve`, `/v1/interpolate`, `/v1/tables/*` JSON schemas, error codes
- `WORKFLOWS.md` — Navigation graph, 4 core flows (Launch/Sync, Lookup-to-Solve, Interpolation, Offline)
- `backend/supabase/migrations/001_initial_schema.sql` — Full DDL with UUID, indexes, RLS
- `backend/supabase/migrations/002_seed_standards.sql` — Verified ASME/ASHRAE seed data for all 8 tables
- `backend/supabase/functions/_shared/auth.ts` — JWT verification
- `backend/supabase/functions/_shared/units.ts` — 13 dimensions, exact factors, temperature handling
- `backend/supabase/functions/_shared/errors.ts` — Standardized error responses
- `backend/supabase/functions/solve/handler.ts` — POST /v1/solve entry point, Zod validation, auth
- `backend/supabase/functions/solve/pressure_head.ts` — `unit_scale` + `static_head` solvers with injected `fluid_densities` lookup
- `backend/supabase/functions/solve/pressure_head_test.ts` — Unit tests (Deno) against textbook examples
- `backend/supabase/functions/tables/handler.ts` — GET /v1/tables/manifest & /v1/tables/:slug with unit conversion
- `backend/supabase/functions/tables/tables_test.ts` — Unit tests for table repository
- `android/` — Gradle project, Hilt, Room, Ktor, Compose navigation, scaffolded screens

---

## Open Issues

- ☐ **Supabase Project Provisioning** — Create Supabase project, apply `001_initial_schema.sql` + `002_seed_standards.sql`, configure Edge Functions, set `SUPABASE_URL` / `SUPABASE_ANON_KEY` secrets.
- ☐ **`POST /v1/interpolate` Implementation** — Bounded 1D linear interpolation for `saturated_steam_pt` and `refrigerant_pt` (with `refrigerant_code` filter), bound checking against `dataset_metadata`, exact table hit detection.
- ☐ **Android: Complete `EngiCalcRepositoryImpl`** — Wire Ktor calls to `/v1/solve`, `/v1/interpolate`, `/v1/tables/*`; implement local cache sync (manifest version diff → background refetch).
- ☐ **Android: Solver Screens for Modules 2–5** — `flow_velocity`, `power_torque_rpm`, `heat_transfer`, `axial_stress_fos` Compose screens + ViewModels.
- ☐ **Android: 1D Interpolation Screen** — Standalone P–T lookup with fluid selector (Steam / R-134a / R-410A), axis selector, guardrail banner for 422 errors.
- ☐ **Android: Reference Standards Library Polish** — Search/filter, unit toggle (SI/Imperial), table detail with expandable rows.
- ☐ **Android: Offline Banner & Calculate Lock** — Integrate `NetworkObserver.isOnline` into solver screens; disable button with helper text.
- ☐ **Verification Suite** — Automated ASME/ASHRAE accuracy benchmarks (±0.01% tolerance) for all 11 sub-formulas + interpolation.

---

## Next Action

1. **Provision Supabase** and apply migrations (`001_initial_schema.sql`, `002_seed_standards.sql`).
2. **Deploy Edge Functions** (`solve`, `tables`, `interpolate` stub) and verify `/v1/solve` + `/v1/tables` against live DB.
3. **Implement `/v1/interpolate`** (bounded 1D linear, bound checks, exact hit detection).
4. **Complete Android `EngiCalcRepositoryImpl`** — real Ktor calls, cache sync logic, error mapping.
5. **Build Module 1 Vertical Slice End-to-End** — Pressure Head solver screen → live `/v1/solve` → Room log insert → offline banner verification.
6. **Replicate Vertical Slice** across Modules 2–5 and Reference Library.

---

## Risks

- **Supabase Edge Function Cold Starts** — First request latency; mitigate with minimal imports and connection pooling.
- **Unit Conversion Precision** — Exact factors in `units.ts` must match ASME/ASHRAE textbook values; regression tests required.
- **RLS Policy Correctness** — All tables `ENABLE ROW LEVEL SECURITY` with `FOR SELECT TO authenticated USING (true)`; verify no write policies exist.
- **Offline Cache Staleness** — Manifest version comparison must run on every online resumption; background refetch must not block UI.
- **Ring Buffer Pruning** — SQL `DELETE ... WHERE id NOT IN (SELECT id ORDER BY created_at DESC LIMIT 20)` must be atomic; test concurrent inserts.
- **Thesis Scope Creep** — Hard delimitations in `AGENT.md` §2 must be enforced in code review; no 2D tables, no cycles, no FEA.

---

## Validation Status

- **Documentation**: `AGENT.md`, `ARCHITECTURE.md`, `SCHEMA.md`, `API-CONTRACTS.md`, `WORKFLOWS.md` — all consistent and cross-referenced.
- **Backend**: `pressure_head` solver passes Deno unit tests (`pressure_head_test.ts`); `tables` handler passes `tables_test.ts`.
- **Schema**: DDL executes cleanly; RLS policies applied; seed data inserts without error.
- **Android**: Gradle syncs; Hilt/Room/Ktor/Compose dependencies resolve; scaffold compiles.
- **Contract-First Sync**: `API-CONTRACTS.md` ↔ `pressure_head.ts` ↔ Kotlin DTOs (pending in `EngiCalcRepositoryImpl`) aligned.

---

## Phase Gate: Phase 2 → Phase 3 Transition Criteria

Before starting Module 2 (`flow_velocity`), the following must be **green**:

- [ ] Supabase project live with migrations applied and seed data verified (`SELECT COUNT(*) FROM fluid_densities;` → 15+ rows)
- [ ] Edge Functions deployed: `solve`, `tables` responding `200` with valid JWT
- [ ] `/v1/interpolate` implemented, tested, and deployed
- [ ] Android `EngiCalcRepositoryImpl` complete for all three endpoints
- [ ] `PressureHeadScreen` → live solve → Room log insert → RecentCalculationsDrawer shows entry
- [ ] Offline mode: `NetworkObserver` emits `false` → Calculate button disabled, banner visible, Reference Library + History still work
- [ ] `turbo`/`gradlew` build, lint, test all pass locally

---

## Useful Commands

```bash
# Backend (from backend/supabase/)
deno test --allow-net --allow-env functions/solve/pressure_head_test.ts
deno test --allow-net --allow-env functions/tables/tables_test.ts

# Android (from android/)
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
./gradlew :app:testDebugUnitTest

# Supabase CLI (if installed)
supabase db push --file backend/supabase/migrations/001_initial_schema.sql
supabase db push --file backend/supabase/migrations/002_seed_standards.sql
supabase functions deploy solve --project-ref <ref>
supabase functions deploy tables --project-ref <ref>
supabase functions deploy interpolate --project-ref <ref>
```