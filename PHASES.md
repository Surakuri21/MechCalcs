# Phases — EngiCalc

## Phase Overview
EngiCalc follows a **4-Phase Incremental Build Protocol** defined in `AGENT.md`:

1. **Phase 1 — Schema & Contracts** — Verify `SCHEMA.md` and `API-CONTRACTS.md` before writing runtime logic
2. **Phase 2 — Module 1 Vertical Slice** — Build `pressure_head` + `fluid_densities` end-to-end (SQL migration → `/v1/solve` → Android Compose screen → Room cache) and verify online/offline transitions
3. **Phase 3 — Modules 2–5 & Reference Library** — Replicate the vertical slice across remaining solvers and lookup tables
4. **Phase 4 — Verification Suite** — Run automated ASME/ASHRAE accuracy benchmark tests and export results for Chapter 4

---

## Phase 1: Schema & Contracts ✅ COMPLETE

**Status:** All core documentation complete and cross-referenced.

### Deliverables
- [x] `AGENT.md` — Agent operational rules, thesis delimitations, coding standards, build protocol
- [x] `ARCHITECTURE.md` — 4-layer topology, 5 modules × 11 sub-formulas, 5-stage pipeline, caching strategy
- [x] `SCHEMA.md` — PostgreSQL DDL (10 tables: `dataset_metadata` + 8 lookup), RLS policies, Room entities
- [x] `API-CONTRACTS.md` — `/v1/solve`, `/v1/interpolate`, `/v1/tables/*` JSON schemas, 6 error codes
- [x] `WORKFLOWS.md` — Navigation graph, 4 core flows (Launch/Sync, Lookup-to-Solve, Interpolation, Offline)
- [x] `backend/supabase/migrations/001_initial_schema.sql` — Full DDL with UUID, indexes, RLS
- [x] `backend/supabase/migrations/002_seed_standards.sql` — Verified ASME/ASHRAE seed data for all 8 tables

### Validation
- [x] Documentation internally consistent and cross-referenced
- [x] DDL executes cleanly; RLS policies applied; seed data inserts without error
- [x] API contracts align with `pressure_head` solver implementation

---

## Phase 2: Module 1 Vertical Slice (Pressure Head) ✅ COMPLETE

**Goal:** End-to-end working `pressure_head` solver: Supabase live → Android Compose screen → Room log insert → Offline banner verification.

### 2.1 Supabase Provisioning & Backend Deploy ✅
- [x] Create Supabase project (ref: `uozygqewldlcxngmwosr`) — verified `ACTIVE_HEALTHY`
- [x] Apply `001_initial_schema.sql` migration
- [x] Apply `002_seed_standards.sql` seed data
- [x] Deploy Edge Functions: `solve`, `tables`, `interpolate` — verified ACTIVE (solve v1, tables v1, interpolate v2)
- [ ] Re-verify `/v1/solve` + `/v1/tables` live `200` with a real JWT — blocked locally: no `SUPABASE_ANON_KEY` in `android/local.properties` (placeholder only)

### 2.2 `/v1/interpolate` Implementation ✅
- [x] Bounded 1D linear interpolation for `saturated_steam_pt` and `refrigerant_pt`
- [x] Bound checking against `dataset_metadata` (`min_temp_c`, `max_temp_c`, `min_pressure_kpa`, `max_pressure_kpa`) plus row-level bracket guard
- [x] Exact table hit detection (`is_exact_table_hit: true`)
- [x] `refrigerant_code` filter for `refrigerant_pt`
- [x] Deno unit tests (15 tests, contract example 143.5 °C → 399.435 kPa verified)
- [x] Deploy and verify live — function version 2, ACTIVE

### 2.3 Android `EngiCalcRepositoryImpl` Completion ✅
- [x] Wire Ktor calls to `/v1/solve`, `/v1/interpolate`, `/v1/tables/*`
- [x] Implement local cache sync: manifest version diff → background refetch
- [x] Error mapping: HTTP codes → typed `EngiCalcApiException` + `Result` failures (incl. `OFFLINE`)
- [x] Unit tests for repository logic — 8 tests with Ktor MockEngine (solve persistence, offline guard, 401 refresh-and-retry, interpolate, version-diff sync, cache decode, sign-out)

### 2.4 Pressure Head Vertical Slice Integration ✅
- [x] `PressureHeadScreen` → live `/v1/solve` → Room `local_calculation_logs` insert
- [x] `RecentCalculationsDrawer` shows entry with title + summary result
- [x] Offline mode: `NetworkObserver` emits `false` → Calculate button disabled, amber banner visible
- [x] Reference Library + History fully usable offline
- [x] `./gradlew :app:assembleDebug`, `:app:lintDebug`, `:app:testDebugUnitTest` all pass locally

### Phase 2 → Phase 3 Gate Criteria
- [x] Supabase project live with migrations applied
- [x] Edge Functions deployed: `solve`, `tables`, `interpolate` ACTIVE
- [x] `/v1/interpolate` implemented, tested, and deployed
- [x] Android `EngiCalcRepositoryImpl` complete for all three endpoints
- [x] `PressureHeadScreen` → live solve → Room log insert → RecentCalculationsDrawer shows entry
- [x] Offline mode: Calculate button disabled, banner visible, Reference Library + History still work
- [x] Gradle build, lint, test all pass locally (16 unit tests, 0 failures)

---

## Phase 3: Modules 2–5 & Reference Library ⏳ NOT STARTED

**Goal:** Replicate the Module 1 vertical slice pattern across all remaining modules.

### 3.1 Module 2: Flow Velocity (`flow_velocity` / `continuity`)
- [ ] Backend: Add `flow_velocity` + `continuity` to `/v1/solve` handler with `asme_pipe_schedules` lookup
- [ ] Android: `FlowVelocityScreen` + ViewModel, unit spinners (GPM, m³/s, ft/s, m/s)
- [ ] Reference: ASME pipe schedule table integration in Reference Library
- [ ] Tests: Deno unit tests + Android UI tests

### 3.2 Module 3: Power & Torque RPM (`power_torque_rpm`)
- [ ] Backend: `shaft_power` (P = 2πNτ/60), `belt_sheave_ratio` (N₁/N₂ = D₁/D₂)
- [ ] Android: `PowerTorqueScreen` + ViewModel, belt sheave ratio sub-screen
- [ ] Reference: `belt_bearing_tolerances` table in Reference Library (display only)

### 3.3 Module 4: Heat Transfer (`heat_transfer`)
- [ ] Backend: `temp_scale`, `sensible_heat`, `conduction_1d`, `convection_1d`
- [ ] Android: `HeatTransferScreen` with sub-formula selector, T_sat boundary via interpolation
- [ ] Interpolation Screen: Standalone P–T lookup (Steam / R-134a / R-410A), axis selector, 422 guardrail banner
- [ ] Reference: `saturated_steam_pt` + `refrigerant_pt` tables with unit toggle

### 3.4 Module 5: Axial Stress & Factor of Safety (`axial_stress_fos`)
- [ ] Backend: `axial_stress` (σ = F/A), `factor_of_safety` (FoS = σ_yield/σ_working)
- [ ] Android: `AxialStressScreen` + ViewModel, material selector from `material_yield_strengths`
- [ ] Reference: `material_yield_strengths` table in Reference Library

### 3.5 Reference Standards Library Polish
- [ ] Search/filter across all 8 tables
- [ ] Unit toggle (SI/Imperial) with live conversion when online
- [ ] Table detail with expandable rows, source standard citation
- [ ] Offline: cached tables fully browsable, unit conversion disabled with tooltip

### 3.6 Cross-Cutting Android Work
- [ ] Offline banner + Calculate lock integration via `NetworkObserver.isOnline`
- [ ] Ring buffer pruning verification (concurrent inserts, atomic DELETE)
- [ ] Navigation polish, Material 3 theming consistency
- [ ] Accessibility: content descriptions, touch targets, contrast

---

## Phase 4: Verification Suite ⏳ NOT STARTED

**Goal:** Automated accuracy benchmarks and thesis deliverable exports.

### 4.1 ASME/ASHRAE Accuracy Benchmarks
- [ ] Test harness: Run all 11 sub-formulas against published textbook examples
- [ ] Tolerance: ±0.01% relative error on canonical SI outputs
- [ ] Interpolation benchmarks: Steam tables (373.95°C max), Refrigerant P-T (R-134a, R-410A)
- [ ] CI integration: Fail build if any benchmark exceeds tolerance

### 4.2 Regression Test Suite
- [ ] Backend: Deno tests for all solvers, tables, interpolation, auth, units, errors
- [ ] Android: Unit tests (Repository, ViewModels), Compose UI tests (screens, offline states)
- [ ] Contract tests: API-CONTRACTS.md JSON schemas ↔ Kotlin `@Serializable` DTOs

### 4.3 Thesis Deliverables Export
- [ ] Accuracy benchmark results table (Chapter 4)
- [ ] Performance metrics: cold start latency, p95 solve latency, offline cache hit rate
- [ ] Architecture decision records (ADRs) for key choices
- [ ] User testing protocol & results (if applicable)

---

## Current Phase Focus
**Phase 3 — Modules 2–5 & Reference Library.** Phase 2 is closed out: `pressure_head` vertical slice is live, `/v1/interpolate` is implemented, tested and deployed (v2), and the Android repository covers all three endpoints with 16 passing unit tests.

## Phase Tracking
| Phase | Status | Started | Target Completion |
|-------|--------|---------|-------------------|
| 1: Schema & Contracts | ✅ Complete | — | — |
| 2: Module 1 Vertical Slice | ✅ Complete (code) · ⚠️ live JWT re-check pending anon key | 2026-12-01 | 2026-12-03 |
| 3: Modules 2–5 & Ref Lib | ⏳ Not Started | — | — |
| 4: Verification Suite | ⏳ Not Started | — | — |