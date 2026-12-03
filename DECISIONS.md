# Decisions — EngiCalc

## ADR Index

| ADR | Title | Status | Date |
|-----|-------|--------|------|
| 001 | 4-Layer Decoupled Architecture (Android → Supabase Gateway → TypeScript Engine → PostgreSQL) | Accepted | 2026-11-30 |
| 002 | Canonical SI Base Units for All Internal Computation | Accepted | 2026-11-30 |
| 003 | Zero Server-Side User State (Stateless Backend) | Accepted | 2026-11-30 |
| 004 | Read-Only Offline Cache with 20-Entry Ring Buffer | Accepted | 2026-11-30 |
| 005 | Bounded 1D Linear Interpolation Only (No Extrapolation) | Accepted | 2026-11-30 |
| 006 | 5 Closed-Form Modules × 11 Sub-Formulas Scope Lock | Accepted | 2026-11-30 |
| 007 | 7 Curated Datasets → 8 Physical PostgreSQL Tables (3NF) | Accepted | 2026-11-30 |
| 008 | Supabase Edge Functions (Deno) as Computation Engine | Accepted | 2026-11-30 |
| 009 | Google OAuth 2.0 via Supabase Auth (JWT Verification) | Accepted | 2026-11-30 |
| 010 | Contract-First Synchronization (API-CONTRACTS.md ↔ TypeScript ↔ Kotlin DTOs) | Accepted | 2026-11-30 |
| 011 | Room Local DB: Serialized JSON Rows for Table Cache | Accepted | 2026-11-30 |
| 012 | Exact Conversion Factors (No Approximations) in `units.ts` | Accepted | 2026-11-30 |
| 013 | Standard Gravitational Acceleration: g = 9.80665 m/s² | Accepted | 2026-11-30 |
| 014 | Zod Validation + Structured JSON Errors (400/401/422) | Accepted | 2026-11-30 |
| 015 | Deno Unit Tests ±0.01% Tolerance Against ASME/ASHRAE | Accepted | 2026-11-30 |

---

## ADR 001: 4-Layer Decoupled Architecture

**Status:** Accepted
**Date:** 2026-11-30

### Context
Need a clean separation between the stateful Android client and a stateless, scalable backend that enforces the "Single Source of Truth on Server" thesis delimitation.

### Decision
Four distinct layers with unidirectional data flow:
1. **Layer 1:** Native Android Client (Kotlin/Compose) — stateful cache, UI, user interaction
2. **Layer 2:** API & Auth Gateway (Supabase) — JWT verification, REST routing, rate limiting
3. **Layer 3:** Deterministic Computation Engine (TypeScript/Deno) — validation, normalization, lookup, evaluation, denormalization
4. **Layer 4:** Single Source of Truth (PostgreSQL) — read-only reference data, RLS policies

### Consequences
- ✅ Enforces thesis delimitation: no server-side user state
- ✅ Computation engine is independently testable (Deno unit tests)
- ✅ PostgreSQL remains pure reference data — no writes from API layer
- ✅ Android offline mode works against local Room cache only
- ⚠️ Network latency on every calculation (mitigated by Supabase Edge Function proximity)
- ⚠️ Cold start latency on Edge Functions (mitigated by minimal imports)

---

## ADR 002: Canonical SI Base Units for All Internal Computation

**Status:** Accepted
**Date:** 2026-11-30

### Context
Engineering inputs arrive in mixed SI/Imperial units. Internal equations must evaluate in a consistent unit system to avoid conversion errors.

### Decision
All 5-stage pipeline computation executes in **canonical SI base units**:
- Pressure: `Pa` (Pascal)
- Length: `m` (meter)
- Area: `m²`
- Volume flow: `m³/s`
- Velocity: `m/s`
- Density: `kg/m³`
- Mass: `kg`
- Power: `W` (Watt)
- Torque: `N·m`
- Rotational speed: `rpm`
- Temperature: `K` (Kelvin)
- Force: `N` (Newton)
- Stress: `Pa`

Exact conversion factors stored in `units.ts` (e.g., `1 psi = 6894.757293168 Pa`, `1 in = 0.0254 m`, `1 GPM = 6.30901964e-5 m³/s`, `1 hp = 745.69987158 W`). Temperature uses affine transforms (°C → K, °F → °R → K).

### Consequences
- ✅ Eliminates unit conversion bugs in equation evaluation
- ✅ Audit trace shows normalized SI inputs for reproducibility
- ✅ Output denormalization to user-requested unit is a single step
- ⚠️ Conversion factors must match ASME/ASHRAE textbook values exactly (regression tests required)

---

## ADR 003: Zero Server-Side User State

**Status:** Accepted
**Date:** 2026-11-30

### Context
Thesis Delimitation 1: "Zero server-side user state — no PostgreSQL tables for user calculation logs, saved projects, custom profiles, or passwords."

### Decision
- **No user tables** in PostgreSQL whatsoever
- **No authentication state** stored server-side beyond Supabase Auth's built-in JWT
- **Calculation history** lives only in Android Room DB (20-entry ring buffer)
- **User preferences** (unit system, theme) stored locally on device
- **Supabase Auth** handles Google OAuth 2.0; Edge Functions only verify JWT

### Consequences
- ✅ Fully stateless backend — horizontally scalable Edge Functions
- ✅ No GDPR/privacy concerns for user data on server
- ✅ Simplified RLS: all tables `FOR SELECT TO authenticated USING (true)` — no write policies
- ✅ Offline-first by design — user data never leaves device
- ⚠️ No cross-device sync (intentional per thesis)
- ⚠️ No server-side analytics on usage patterns

---

## ADR 004: Read-Only Offline Cache with 20-Entry Ring Buffer

**Status:** Accepted
**Date:** 2026-11-30

### Context
Thesis Delimitations 3 & 4: Offline mode serves cached reference tables + latest 20 calculations. No offline equation execution or background sync queues.

### Decision
**Two Room entities:**
1. `CachedReferenceTableEntity` — one row per dataset slug, stores serialized JSON rows + bounds metadata + version + cached timestamp
2. `LocalCalculationLogEntity` — ring buffer capped at 20 entries via SQL: `DELETE FROM local_calculation_logs WHERE id NOT IN (SELECT id FROM local_calculation_logs ORDER BY created_at DESC LIMIT 20)`

**Offline behavior:**
- `NetworkObserver` exposes `StateFlow<Boolean> isOnline`
- When `false`: solver screens show amber "Offline Read-Only Mode" banner, `Calculate` button disabled
- Reference Library + Recent Calculations remain fully functional
- On online resumption: manifest version diff → background refetch (non-blocking)

### Consequences
- ✅ Deterministic storage bound (20 calculations max)
- ✅ No background sync complexity or queue management
- ✅ Reference tables versioned via `dataset_metadata.version` integer
- ⚠️ Cache staleness possible if manifest not checked on resume (mitigated by mandatory version diff on online transition)
- ⚠️ Ring buffer pruning must be atomic (test concurrent inserts)

---

## ADR 005: Bounded 1D Linear Interpolation Only (No Extrapolation)

**Status:** Accepted
**Date:** 2026-11-30

### Context
Thesis Delimitation 4: "No Extrapolation — 1D linear interpolation must check bounds and reject out-of-range with HTTP 422."

### Decision
- Only **1D linear interpolation** on `saturated_steam_pt` (temp_c → pressure_kpa or vice versa) and `refrigerant_pt` (with `refrigerant_code` filter)
- Formula: `y = y1 + ((x - x1) / (x2 - x1)) * (y2 - y1)`
- **Bound checking** against `dataset_metadata.min_temp_c`, `max_temp_c`, `min_pressure_kpa`, `max_pressure_kpa`
- **Exact table hit detection**: if input matches a row's `temp_c` or `pressure_kpa` exactly, return that row directly (`is_exact_table_hit: true`)
- **Out-of-bounds** → HTTP 422 with `OUT_OF_TABLE_BOUNDS` error code, bounds in response
- **No 2D interpolation**, no superheated steam grids, no property interpolation beyond P-T

### Consequences
- ✅ Mathematically sound — linear interpolation is valid for smooth P-T saturation curves
- ✅ Clear error contract for clients (422 with bounds)
- ✅ Enforces thesis scope — no hidden extrapolation
- ⚠️ Client must handle 422 gracefully (show bounds, disable input)
- ⚠️ Refrigerant tables require `refrigerant_code` filter (composite index on `refrigerant_code, temp_c`)

---

## ADR 006: 5 Closed-Form Modules × 11 Sub-Formulas Scope Lock

**Status:** Accepted
**Date:** 2026-11-30

### Context
Thesis Delimitation 5: "Strict Module & Dataset Scope — implement ONLY the 5 Closed-Form Calculation Modules and 7 Curated Reference Datasets."

### Decision
**Modules (with bidirectional solvers):**
1. `pressure_head` — `unit_scale`, `static_head`
2. `flow_velocity` — `continuity`
3. `power_torque_rpm` — `shaft_power`, `belt_sheave_ratio`
4. `heat_transfer` — `temp_scale`, `sensible_heat`, `conduction_1d`, `convection_1d`
5. `axial_stress_fos` — `axial_stress`, `factor_of_safety`

**Datasets (8 physical tables):**
1. `fluid_densities` — Module 1
2. `asme_pipe_schedules` — Module 2
3. `saturated_steam_pt` — Module 4 + Interpolation
4. `refrigerant_pt` — Module 4 + Interpolation
5. `belt_bearing_tolerances` — Module 3 + Reference
6. `material_yield_strengths` — Module 5
7. `fastener_torques` — Standalone Reference
8. `duct_friction` — Standalone Reference

**Explicitly excluded:** 2D superheated steam grids, Rankine/refrigeration cycles, beam bending solvers, FEA, CFD, CAD tools.

### Consequences
- ✅ Scope creep prevented by hard delimitations in `AGENT.md`
- ✅ Fixed implementation surface — 11 sub-formulas, 8 tables
- ✅ Verification suite has finite, known test cases
- ⚠️ Feature requests for excluded items must be rejected (thesis constraint)

---

## ADR 007: 7 Curated Datasets → 8 Physical PostgreSQL Tables (3NF)

**Status:** Accepted
**Date:** 2026-11-30

### Context
Seven curated reference datasets from thesis Chapters 1 & 2. Need 3NF without polymorphic columns.

### Decision
Map to `dataset_metadata` (central registry) + 8 physical tables:
- Dataset 7 (`fastener_torques` + `duct_friction`) splits into two tables due to different column schemas
- All tables use `UUID PRIMARY KEY DEFAULT gen_random_uuid()`
- `dataset_metadata` tracks: `slug`, `display_name`, `category_number (1-7)`, `linked_module` (NULL for standalone), `source_standard`, `version`, `supports_interpolation`, `min/max bounds`
- Unique constraints where natural keys exist (e.g., `asme_pipe_schedules`: `nominal_pipe_size + schedule`)
- Indexes on interpolation lookup columns (`temp_c`, `pressure_kpa`, `refrigerant_code`)

### Consequences
- ✅ 3NF compliant — no polymorphic columns, no JSON blobs in lookup tables
- ✅ `dataset_metadata` enables manifest version checking for Android cache sync
- ✅ Bounds metadata centralized for interpolation guardrails
- ✅ RLS policies applied uniformly via DO loop

---

## ADR 008: Supabase Edge Functions (Deno) as Computation Engine

**Status:** Accepted
**Date:** 2026-11-30

### Context
Need a serverless, TypeScript-native compute layer co-located with PostgreSQL for low-latency reference data access.

### Decision
- **Deno runtime** (not Node.js) — native TypeScript, built-in test runner, standard library
- **Edge Functions** deployed globally via Supabase — low latency, automatic scaling
- **Shared modules** in `_shared/`: `auth.ts`, `units.ts`, `errors.ts`
- **Per-endpoint handlers**: `solve/handler.ts`, `tables/handler.ts`, `interpolate/index.ts`
- **Module solvers** as separate files: `solve/pressure_head.ts`, etc.

### Consequences
- ✅ TypeScript end-to-end (shared types with Android DTOs via API-CONTRACTS.md)
- ✅ Deno test runner for unit tests (`deno test --allow-net --allow-env`)
- ✅ Cold starts ~100-200ms (acceptable for field operations)
- ✅ Direct PostgreSQL access via Supabase client (no extra network hop)
- ⚠️ Deno ecosystem smaller than Node (mitigated by stdlib + minimal deps)
- ⚠️ Bundle size limits (mitigated by tree-shaking, no heavy deps)

---

## ADR 009: Google OAuth 2.0 via Supabase Auth

**Status:** Accepted
**Date:** 2026-11-30

### Context
Need authentication for field engineers without password management.

### Decision
- **Supabase Auth** with Google OAuth 2.0 provider
- **Android**: Google Sign-In → ID token → Supabase `signInWithIdToken()` → access token + refresh token persisted locally (EncryptedSharedPreferences)
- **Edge Functions**: Verify JWT via `supabase.auth.getUser()` in `_shared/auth.ts`
- **No custom auth tables**, no password reset flows, no email/password

### Consequences
- ✅ Zero auth maintenance — Google handles identity, Supabase handles sessions
- ✅ JWT verification in Edge Functions is stateless
- ✅ Refresh token rotation handled by Supabase client library
- ⚠️ Requires Google Cloud Console OAuth consent screen setup
- ⚠️ Offline: cached JWT may expire — app must handle 401 and re-auth silently

---

## ADR 010: Contract-First Synchronization

**Status:** Accepted
**Date:** 2026-11-30

### Context
Backend (TypeScript), Android (Kotlin), and documentation must stay in sync for API contracts.

### Decision
**Single source of truth:** `API-CONTRACTS.md` defines canonical JSON schemas for all endpoints.
- Any change to request/response fields → update `API-CONTRACTS.md` FIRST
- Then update TypeScript Zod schemas in Edge Functions
- Then update Kotlin `@Serializable` DTOs in `android/data/remote/dto/`
- CI check: `API-CONTRACTS.md` ↔ TypeScript ↔ Kotlin alignment (future automation)

### Consequences
- ✅ Prevents drift between client/server contracts
- ✅ Documentation always reflects implementation
- ✅ Enables generated client code (future)
- ⚠️ Manual discipline required — no automated enforcement yet

---

## ADR 011: Room Local DB: Serialized JSON Rows for Table Cache

**Status:** Accepted
**Date:** 2026-11-30

### Context
Need to cache 8 reference tables (varying schemas) locally for offline access.

### Decision
**Single table** `cached_reference_tables` with one row per dataset slug:
- `slug` (PK), `displayName`, `sourceStandard`, `version`, `supportsInterpolation`, bounds columns
- `rowsJson: String` — serialized JSON array of all table rows (using Kotlin `@Serializable` models)
- `cachedAtEpochMs: Long` — for staleness detection

**Alternative considered:** Separate Room entity per table — rejected due to schema migration complexity and 8× boilerplate.

### Consequences
- ✅ Simple schema — one entity, one DAO, easy migrations
- ✅ Version check is single query: `SELECT slug, version FROM cached_reference_tables`
- ✅ Offline browsing: deserialize `rowsJson` → same UI as online
- ⚠️ Full table rewrite on any change (acceptable — reference tables small, infrequent updates)
- ⚠️ No partial queries offline (full table in memory — acceptable for ≤500 rows/table)

---

## ADR 012: Exact Conversion Factors (No Approximations) in `units.ts`

**Status:** Accepted
**Date:** 2026-11-30

### Context
Engineering calculations require traceable, standard-conformant unit conversions.

### Decision
All conversion factors in `backend/supabase/functions/_shared/units.ts` use **exact defined values** from SI/ISO/ASME standards:
- `1 in = 0.0254 m` (exact by definition)
- `1 psi = 6894.757293168 Pa` (exact: 1 lbf/in² × 4.4482216152605 N/lbf ÷ (0.0254 m/in)²)
- `1 GPM = 6.30901964e-5 m³/s` (exact: 231 in³/gal × (0.0254)³ m³/in³ ÷ 60 s/min)
- `1 hp = 745.69987158 W` (exact: 550 ft·lbf/s × 1.3558179483314004 N·m/ft·lbf)
- Temperature: affine transforms only (°C → K: +273.15; °F → °R: +459.67; °R → K: ×5/9)

No approximate factors (e.g., no "1 psi ≈ 6895 Pa").

### Consequences
- ✅ Reproducible results matching textbook examples exactly
- ✅ Audit trace shows canonical SI values with full precision
- ✅ Regression tests can assert exact expected outputs
- ⚠️ Must verify against ASME/ASHRAE published values (done in seed data validation)

---

## ADR 013: Standard Gravitational Acceleration: g = 9.80665 m/s²

**Status:** Accepted
**Date:** 2026-11-30

### Context
`static_head` formula `P = ρ·g·h` requires a standard `g` value.

### Decision
Use **standard gravity** `g = 9.80665 m/s²` (exact value defined by CGPM, 1901) — not local gravity approximation.

### Consequences
- ✅ Consistent with ASME/ASHRAE textbook examples
- ✅ Reproducible across all deployments
- ⚠️ Field engineers at different latitudes may expect local g — documented as standard reference value

---

## ADR 014: Zod Validation + Structured JSON Errors (400/401/422)

**Status:** Accepted
**Date:** 2026-11-30

### Context
Edge Functions need robust input validation and consistent error responses.

### Decision
- **Zod** for all request payload validation (schemas co-located with handlers)
- **Standardized error shape** via `_shared/errors.ts`:
  ```typescript
  interface EngiCalcHttpError {
    status: "error";
    error_code: string;  // INVALID_PAYLOAD | UNAUTHORIZED | REFERENCE_RECORD_NOT_FOUND | OUT_OF_TABLE_BOUNDS | PHYSICAL_CONSTRAINT_VIOLATION
    message: string;
    details?: Record<string, unknown>;
  }
  ```
- **HTTP status mapping**: 400 (schema), 401 (auth), 404 (not found), 422 (bounds/physics)
- **CORS headers** on all responses

### Consequences
- ✅ Type-safe validation at runtime
- ✅ Consistent error handling on Android side (sealed result classes)
- ✅ Audit-friendly — every error has a code and message
- ⚠️ Zod adds ~50KB to bundle (acceptable)

---

## ADR 015: Deno Unit Tests ±0.01% Tolerance Against ASME/ASHRAE

**Status:** Accepted
**Date:** 2026-11-30

### Context
Numerical correctness is the primary quality attribute for an engineering solver.

### Decision
- Every solver function has a `*_test.ts` file using `Deno.test()`
- Test cases sourced from **published ASME/ASHRAE textbook examples** with known inputs/outputs
- **Tolerance:** ±0.01% relative error on canonical SI output values
- Temperature tests use exact Kelvin values
- Interpolation tests verify both interpolated and exact-hit cases
- Out-of-bounds tests verify 422 response with correct bounds

### Consequences
- ✅ Mathematical correctness verified against authoritative sources
- ✅ Regression detection for any refactoring
- ✅ Test results exportable for thesis Chapter 4
- ⚠️ Requires maintaining test cases as implementation evolves
- ⚠️ Tolerance tight — floating-point edge cases must be handled (use `Math.abs(actual - expected) / expected < 1e-4`)

---

## Pending Decisions (Not Yet ADRs)

| Topic | Status | Notes |
|-------|--------|-------|
| JWT Algorithm: HS256 (dev) → RS256 + JWKS (prod) | Deferred | Supabase Auth handles this; revisit at production deploy |
| Android Dependency Injection: Hilt vs Koin | Decided: Hilt | Already scaffolded |
| HTTP Client: Ktor vs Retrofit | Decided: Ktor | Already scaffolded |
| CI/CD Pipeline (GitHub Actions) | Not Started | Needed for Phase 2 gate automation |
| Supabase Project Region Selection | Pending | Choose closest to target users (SG/JP for PH) |
| Error Reporting / Crashlytics Integration | Not Started | Post-Phase 2 |