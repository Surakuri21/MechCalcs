# EngiCalc — Phase 1 & Phase 2 Design Specification

**Date:** 2026-12-01  
**Status:** Approved  
**Scope:** Repository Foundation, PostgreSQL 3NF Schema + ASME/ASHRAE Seed Migrations, Shared Computation Engine, `/v1/tables`, Module 1 (`pressure_head`) Vertical Slice, and Android Client Vertical Slice

---

## 1. Intent & Why

**EngiCalc** is a cloud-based mechanical engineering solver and reference system for field operations (Southern City Colleges thesis). Field mechanical engineers currently switch between static printed handbooks and disconnected calculators, creating manual transcription and interpolation errors and losing access to reference standards in signal-restricted mechanical rooms.

EngiCalc solves this by enforcing a **single source of truth** on a stateless Supabase backend (PostgreSQL reference datasets + TypeScript Edge Functions for unit normalization, relational lookup injection, and deterministic solving) paired with a native Android client (Kotlin + Jetpack Compose) that caches retrieved reference tables and the latest **20 device-local calculation results** in Room/SQLite for **Read-Only Offline Mode**.

Following incremental delivery, **Phase 1 & Phase 2** establish the clean monorepo foundation, database schema/seeds, shared backend engine, `/v1/tables`, and the complete **Module 1 (`pressure_head`)** end-to-end vertical slice before expanding to Modules 2–5 and `/v1/interpolate` in Phase 3.

---

## 2. Goals, Non-Goals, and Anti-Goals

### Goals (In Scope for Phase 1 & 2)
1. **Commit Locked Blueprints:** Store `AGENT.md`, `ARCHITECTURE.md`, `SCHEMA.md`, `API-CONTRACTS.md`, and `WORKFLOWS.md` at the repository root.
2. **Monorepo Scaffolding:** Separate `backend/supabase/` (Deno/TypeScript + SQL migrations) from `android/` (Gradle Kotlin + Jetpack Compose + Room).
3. **Database Schema & Verified Seeds:**
   - `001_initial_schema.sql`: `dataset_metadata` + all 8 normalized 3NF reference tables, `CHECK` constraints, indexes, and read-only RLS (`SELECT TO authenticated`).
   - `002_seed_standards.sql`: Realistic, verifiable ASME/ASHRAE rows for all 8 tables with `dataset_metadata` bounds matching the exact min/max values of seeded rows.
4. **Shared Backend Engine (`_shared/`):**
   - `units.ts`: Deterministic SI/Imperial normalization & denormalization registry covering all dimensions required across the 5 modules (pressure, length/head, area, density, volumetric flow, velocity, power, torque, angular speed, temperature, force, stress).
   - `auth.ts`: Supabase JWT extraction/verification + user-scoped Supabase client helper so RLS is enforced on all DB queries.
   - `errors.ts`: Standardized JSON error builder (`400 INVALID_PAYLOAD`, `401 UNAUTHORIZED`, `404 REFERENCE_RECORD_NOT_FOUND`, `422 OUT_OF_TABLE_BOUNDS`, `422 PHYSICAL_CONSTRAINT_VIOLATION`).
5. **Reference Table Endpoints (`tables/`):** `GET /v1/tables/manifest` and `GET /v1/tables/:slug` across all 8 valid table slugs.
6. **Module 1 Solver (`solve/`):** `POST /v1/solve` supporting `module = "pressure_head"` with sub-formulas:
   - `unit_scale` (`P_out = P_in`, target `P`)
   - `static_head` (`P = rho * g * h`, `g = 9.80665 m/s²`, bidirectional targets `P`, `rho`, `h`, with optional `injected_reference` to `fluid_densities.density_kg_m3`).
7. **TDD Test Suite (RED → GREEN → REFACTOR):**
   - **Backend Deno Tests:**
     - `_shared/units_test.ts`: Verify SI/Imperial normalization & denormalization factors and unknown-unit errors.
     - `solve/pressure_head_test.ts`: Verify `unit_scale` and bidirectional `static_head` (`P`, `rho`, `h`) with mixed SI/Imperial units (`psi`, `kPa`, `bar`, `Pa`, `ft`, `m`, `lb/ft³`, `kg/m³`) within `±0.01%` accuracy, relational `fluid_densities` lookup via test double, and `400`/`404`/`422` error paths.
     - `tables/tables_test.ts`: Verify `/v1/tables/manifest`, `/v1/tables/:slug` (`200 OK`), unknown slug (`404`), and missing/invalid JWT (`401`).
   - **Android JVM Unit Tests (`android/app/src/test/`):**
     - `@Serializable` DTO round-trip tests matching `API-CONTRACTS.md`.
     - `PressureHeadViewModel` state tests (offline lock, `SOLVE FOR = rho` disabling fluid picker/manual `rho`, fluid chip lock/clear).
     - Room `LocalCalculationLogDao` 20-row ring-buffer pruning test.
8. **Android Vertical Slice (`android/`):**
   - Package `com.scc.engicalc` with `data/`, `domain/`, and `ui/` layers.
   - Google OAuth 2.0 via Supabase Auth + persisted local session (launchable offline once authenticated).
   - Room DB with `CachedReferenceTableEntity` and `LocalCalculationLogEntity` (strictly capped at the latest 20 entries).
   - `NetworkObserver` (`ConnectivityManager` -> `StateFlow<Boolean>`).
   - Screens: Sign-In / Session Gate, Home Dashboard, Module 1 (`Pressure & Hydraulic Head`) Solver Screen (`SOLVE FOR` target selector, searchable `Fluid Densities` bottom sheet, mixed unit selectors, audit trace card), Reference Standards Library (+ table detail & unit toggle), and Recent Calculations Drawer.
   - Offline verification: when `isOnline == false`, disable `Calculate` with lock badge/helper text while keeping cached tables and last 20 local logs accessible.

### Non-Goals (Deferred to Phase 3 & 4)
- Runtime implementations of Modules 2–5 (`flow_velocity`, `power_torque_rpm`, `heat_transfer`, `axial_stress_fos`) inside `/v1/solve`.
- Runtime implementation of `POST /v1/interpolate` (only directory scaffolding/placeholder in `backend/supabase/functions/interpolate/` during Phase 1–2).
- Automated ASME/ASHRAE Chapter 4 benchmark export suite across all 5 modules.

### Anti-Goals (Hard Thesis Delimitations — Never Build)
- Zero PostgreSQL tables for user calculation logs, saved projects, user profiles, or passwords.
- Zero client-side math solvers, unit conversion formulas, or interpolation logic in Kotlin.
- Zero offline calculation execution or background sync/outbox queues.
- Zero extrapolation beyond `dataset_metadata` bounds.
- Zero unrequested solvers (2D steam grids, Rankine/vapor-compression cycles, beam bending, FEA, CFD, CAD).

---

## 3. Architectural Approach & Trade-Offs

### Considered Approaches
1. **Approach 1: Pure Supabase-Native Vertical Slice *(Chosen)***
   - Separate Supabase Edge Functions (`solve/`, `tables/`, `interpolate/` placeholder) over `_shared/`, querying PostgreSQL via `@supabase/supabase-js` with the caller's Bearer JWT (enforcing RLS).
   - Android uses Ktor Client + `kotlinx.serialization` (`@Serializable` DTOs per `AGENT.md`), Room DB, `ConnectivityManager`, and Google Credential Manager + Supabase Auth configured via `local.properties` -> `BuildConfig`.
   - *Trade-off:* Pure alignment with the thesis single-source-of-truth architecture and zero throwaway mock layers in Android production code; requires `deno` installed locally to run `deno test`, and Supabase/Google OAuth credentials in `local.properties` for live cloud testing.
2. **Approach 2: Supabase-Native + Debug-Only Emulator Sandbox *(Rejected)***
   - Adds a `DEBUG`-only local repository pre-seeded with `fluid_densities` and mocked solver responses on Android.
   - *Why rejected:* Risks blurring the strict server-only computation boundary even in debug builds.
3. **Approach 3: Retrofit/Gson + Single Edge Router *(Dropped)***
   - Conflicts with `AGENT.md` (`@Serializable` DTOs and separate `solve/`, `interpolate/`, `tables/` function directories).

---

## 4. Technical Decisions ("The How")

### 4.1 Backend Routing & Auth (`backend/supabase/functions/`)
- **Dual Path Compatibility:** Supabase Edge Functions invoke `functions/solve/index.ts` at `/functions/v1/solve` (receiving `/solve` or `/v1/solve` depending on gateway configuration). Each entrypoint (`solve`, `tables`) normalizes the URL pathname to accept both `/v1/<endpoint>...` and `/<endpoint>...` (and `/` for `solve`), plus `OPTIONS` CORS preflight.
- **JWT + RLS Enforcement:** `_shared/auth.ts` extracts `Authorization: Bearer <token>`, creates a request-scoped Supabase client (`createClient(SUPABASE_URL, SUPABASE_ANON_KEY, { global: { headers: { Authorization } } })`), and verifies the user via `supabase.auth.getUser()`. Missing/invalid tokens return `401 UNAUTHORIZED`. All table reads use this user-scoped client so PostgreSQL RLS `authenticated` policies are genuinely enforced.
- **Testability Seam:** `solve` accepts an injected `ReferenceLookup` dependency (`fetchRecordById(tableSlug, recordId)`) so `pressure_head_test.ts` can verify Stages 1–5 hermetically in Deno without requiring a live PostgreSQL instance.

### 4.2 Module 1 (`pressure_head`) & API Contract (`API-CONTRACTS.md`)
- **Exact `POST /v1/solve` Request Envelope:**
  ```json
  {
    "module": "pressure_head",
    "sub_formula": "static_head",
    "target_variable": "P",
    "output_unit": "psi",
    "inputs": {
      "h": { "value": 10.0, "unit": "m" }
    },
    "injected_reference": {
      "table_slug": "fluid_densities",
      "record_id": "<uuid>",
      "parameter_key": "density_kg_m3"
    }
  }
  ```
- **Exact `POST /v1/solve` `200 OK` Response Envelope:**
  ```json
  {
    "status": "ok",
    "module": "pressure_head",
    "sub_formula": "static_head",
    "result": {
      "variable": "P",
      "value": 14.205,
      "unit": "psi",
      "canonical_si": { "value": 97890.0, "unit": "Pa" },
      "alternate_display": { "value": 97.89, "unit": "kPa" }
    },
    "audit_trace": {
      "governing_equation": "P = rho * g * h",
      "normalized_si_inputs": {
        "rho": { "value": 998.2, "unit": "kg/m^3" },
        "g": { "value": 9.80665, "unit": "m/s^2" },
        "h": { "value": 10.0, "unit": "m" }
      },
      "injected_reference": {
        "table_slug": "fluid_densities",
        "record_id": "<uuid>",
        "label": "Water (Liquid at 20°C, 1 atm: 998.2 kg/m³)",
        "source_standard": "ASHRAE Fundamentals"
      }
    }
  }
  ```
- **Exact `GET /v1/tables/manifest` & `GET /v1/tables/:slug` Contracts (`API-CONTRACTS.md`):**
  - `GET /v1/tables/manifest`: Returns a JSON array `[ <rows from dataset_metadata> ]`.
  - `GET /v1/tables/:slug`: Returns `{ "metadata": { ... }, "rows": [ ... ] }` for valid slugs (`fluid_densities`, `asme_pipe_schedules`, `saturated_steam_pt`, `refrigerant_pt`, `belt_bearing_tolerances`, `material_yield_strengths`, `fastener_torques`, `duct_friction`). Supports optional `?unit_system=si|imperial` when online so server-side unit conversion powers the Table Detail unit toggle; offline mode renders the cached canonical SI rows from Room (zero conversion math in Kotlin).
- **Exact Error JSON Envelope (`errors.ts`):**
  `{ "status": "error", "error_code": "<CODE>", "message": "<human-readable message>" }` (with optional `bounds` object for `422 OUT_OF_TABLE_BOUNDS`).
  Codes: `400 INVALID_PAYLOAD`, `401 UNAUTHORIZED`, `404 REFERENCE_RECORD_NOT_FOUND`, `422 OUT_OF_TABLE_BOUNDS`, `422 PHYSICAL_CONSTRAINT_VIOLATION`.
- **Canonical Units in `_shared/units.ts`:**
  - *Pressure / Stress:* `Pa`, `kPa`, `MPa`, `bar`, `psi`, `atm`, `mmHg`, `inH2O`.
  - *Length / Head:* `m`, `mm`, `cm`, `km`, `ft`, `in`.
  - *Density:* `kg/m^3`, `g/cm^3`, `lb/ft^3`, `sg` (specific gravity, `1 sg = 1000 kg/m^3`).
  - *Additional dimensions for Phase 3 readiness in `units.ts`:* `area` (`m^2`, `cm^2`, `mm^2`, `ft^2`, `in^2`), `volumetric_flow` (`m^3/s`, `L/s`, `L/min`, `m^3/h`, `GPM`, `CFM`), `velocity` (`m/s`, `ft/s`, `km/h`, `mph`), `power` (`W`, `kW`, `hp`, `BTU/h`), `torque` (`N·m`, `Nm`, `kN·m`, `lb·ft`, `lb·in`), `angular_speed` (`rpm`, `rad/s`), `temperature` (`K`, `C`, `F`, `R`), `force` (`N`, `kN`, `lbf`).
- **Sub-Formula Rules (`pressure_head`):**
  - `unit_scale`: `target_variable` must be `"P"`. Requires `inputs.P` (`{ value, unit }`) and no `injected_reference`. Converts `inputs.P` to canonical `Pa` and denormalizes to `output_unit`. (Allows any finite real pressure value.) `audit_trace` emits `governing_equation: "P_out = P_in"` and `normalized_si_inputs: { "P": { "value": <Pa>, "unit": "Pa" } }`.
  - `static_head`: `P = rho * g * h` (`g = 9.80665 m/s²`), `target_variable` in `{"P", "rho", "h"}`.
    - Known `rho` (when `target_variable` is `"P"` or `"h"`): supplied EITHER via `inputs.rho` OR via `injected_reference` (`table_slug: "fluid_densities"`, `record_id`, `parameter_key: "density_kg_m3"`). Providing both or neither returns `400 INVALID_PAYLOAD`. If `record_id` does not exist, returns `404 REFERENCE_RECORD_NOT_FOUND`.
    - Physical guardrails (`422 PHYSICAL_CONSTRAINT_VIOLATION`): `rho <= 0`, `h <= 0`, or `P <= 0` when supplied as known inputs in `static_head`.
    - Exact rearrangements:
      - `P = rho * 9.80665 * h`
      - `h = P / (rho * 9.80665)`
      - `rho = P / (9.80665 * h)`
- **`alternate_display` Pairing (`[Our Call]`):**
  - SI pressure (`Pa`, `kPa`, `MPa`, `bar`, `atm`, `mmHg`) -> `psi`; Imperial pressure (`psi`, `inH2O`) -> `kPa`.
  - SI length (`m`, `mm`, `cm`, `km`) -> `ft`; Imperial length (`ft`, `in`) -> `m`.
  - SI density (`kg/m^3`, `g/cm^3`, `sg`) -> `lb/ft^3`; Imperial density (`lb/ft^3`) -> `kg/m^3`.

### 4.3 PostgreSQL 3NF Schema & Seed Strategy (`SCHEMA.md`)
- **Verbatim 3NF Tables (`001_initial_schema.sql`):** Implements the exact DDL specified in `SCHEMA.md` (stored at repo root):
  - `dataset_metadata` (`slug` PK, `display_name`, `category_number` 1..7, `linked_module`, `source_standard`, `version`, `supports_interpolation`, `min_temp_c`, `max_temp_c`, `min_pressure_kpa`, `max_pressure_kpa`, `updated_at`)
  - `fluid_densities` (`id` UUID PK, `fluid_name`, `condition_label`, `density_kg_m3`, `specific_gravity`, `source_standard`)
  - `asme_pipe_schedules` (`id` UUID PK, `nominal_pipe_size`, `nps_inches`, `schedule`, `outer_diameter_mm`, `wall_thickness_mm`, `inner_diameter_mm`, `internal_area_m2`, `source_standard`)
  - `saturated_steam_pt` (`id` UUID PK, `temp_c` UNIQUE, `pressure_kpa`, `hf_kj_kg`, `hg_kj_kg`, `source_standard`)
  - `refrigerant_pt` (`id` UUID PK, `refrigerant_code`, `temp_c`, `pressure_kpa`, `source_standard`, UNIQUE `(refrigerant_code, temp_c)`)
  - `belt_bearing_tolerances` (`id` UUID PK, `component_type`, `designation`, `nominal_size_range_mm`, `tolerance_min_mm`, `tolerance_max_mm`, `recommended_application`, `source_standard`)
  - `material_yield_strengths` (`id` UUID PK, `material_name`, `grade_standard`, `yield_strength_mpa`, `ultimate_tensile_mpa`, `elastic_modulus_gpa`, `source_standard`)
  - `fastener_torques` (`id` UUID PK, `standard_system`, `thread_size`, `property_class_or_grade`, `dry_torque_nm`, `lubricated_torque_nm`, `proof_load_kn`, `source_standard`)
  - `duct_friction` (`id` UUID PK, `duct_material`, `equivalent_diameter_mm`, `airflow_l_s`, `velocity_m_s`, `friction_loss_pa_per_m`, `source_standard`)
  - RLS enabled on all 9 tables with `FOR SELECT TO authenticated USING (true)`.
- **`002_seed_standards.sql` Coverage:**
  - `fluid_densities`: ~12–15 common field fluids (Water at 4°C / 20°C / 60°C / 100°C, Seawater, Diesel, Gasoline, SAE 30 Oil, Hydraulic Oil ISO VG 46, Ethylene Glycol 50%, Glycerin, Mercury, Air at 20°C 1 atm).
  - `asme_pipe_schedules`: Standard ASME B36.10M Sch 40 & Sch 80 sizes (1/2" through 12").
  - `saturated_steam_pt`: Verified ASME Steam Tables points spanning `0.01°C` to `373.95°C` with `dataset_metadata` `min_temp_c`/`max_temp_c`/`min_pressure_kpa`/`max_pressure_kpa` matching the exact seeded extrema.
  - `refrigerant_pt`: Verified ASHRAE R-134a and R-410A P–T saturation rows with `dataset_metadata` recording the overall seeded table envelope (`[Our Call]`: Phase 3 `/v1/interpolate` will compute per-`refrigerant_code` bounds directly from `refrigerant_pt` rows).
  - `belt_bearing_tolerances`, `material_yield_strengths`, `fastener_torques`, `duct_friction`: Verified representative rows per standard.

### 4.4 Android Architecture (`android/`)
- **Build Configuration:** Gradle Kotlin DSL (`build.gradle.kts`), `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`, Java 17/21 target matching local JDK 21.
- **Secrets & Config:** Read `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `GOOGLE_WEB_CLIENT_ID` from `local.properties` into `BuildConfig` (defaulting to `""` if omitted so compilation succeeds cleanly; if empty at runtime, Sign-In displays a configuration notice rather than crashing).
- **Networking & Auth:** Ktor Client (`OkHttp` engine + `ContentNegotiation` + `kotlinx.serialization`) + Supabase Auth (`supabase-kt` Auth/ComposeAuth or direct Supabase Auth REST + Credential Manager ID token + DataStore/EncryptedSharedPreferences token persistence) so an authenticated session survives offline restarts.
- **Local Cache (Room — Exact `SCHEMA.md` Entities & `WORKFLOWS.md` Sync):**
  - `CachedReferenceTableEntity(slug, displayName, sourceStandard, version, supportsInterpolation, minTempC, maxTempC, minPressureKpa, maxPressureKpa, rowsJson, cachedAtEpochMs)`
  - `LocalCalculationLogEntity(id, moduleSlug, subFormulaSlug, titleLabel, summaryResult, requestJson, responseJson, createdAtEpochMs)`
  - **Cache Sync Trigger:** On launch/login when `isOnline == true`, fetch `GET /v1/tables/manifest`; eagerly sync stale/missing `fluid_densities` immediately (so Module 1's picker works smoothly) and re-fetch any other cached table whose `version` changed or any table opened by the user (`[Our Call]`: eager prefetch of all 8 small reference tables on login runs in background so offline Reference Library works immediately after first login).
  - **20-Row Ring Buffer:** After inserting a `LocalCalculationLogEntity`, DAO executes `DELETE FROM local_calculation_logs WHERE id NOT IN (SELECT id FROM local_calculation_logs ORDER BY createdAtEpochMs DESC LIMIT 20)`.
- **Module 1 & Dashboard UX (`WORKFLOWS.md` + `[Our Call]`):**
  - **Home Dashboard (`[Our Call]`):** Display all 5 calculation modules so thesis scope is visible, with Module 1 (`Pressure & Hydraulic Head`) active and Modules 2–5 badged *"Phase 3"* (disabled), plus navigation to Reference Standards Library and Recent Calculations Drawer.
  - **Module 1 Solver Controls:** Sub-formula tabs (`Unit Scale` vs `Static Head`), `SOLVE FOR` radio selector (`P`, `rho`, `h` on `Static Head`), mixed unit dropdowns, **Select from Table** button opening searchable `Fluid Densities` bottom sheet. When a fluid row is selected, `rho` locks with a verified standard chip (with `×` clear button to return to manual entry); when `target_variable == "rho"`, both manual `rho` input and the table picker are disabled.
- **Connectivity & Offline UX:**
  - `NetworkObserver` wraps `ConnectivityManager.NetworkCallback` (checking `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`) as `StateFlow<Boolean>`.
  - Top bar shows green **Cloud Connected** or amber **Offline Mode (Read-Only Cache)**.
  - When offline, Module 1 inputs stay editable, `Calculate` is disabled with lock icon and `"Internet required for verified server computation."`, while Reference Standards Library and Recent Calculations Drawer (last 20 entries) work offline.

---

## 5. What's Left to the Builder

1. **Exact Dependency Versions:** Select compatible Gradle plugin, Kotlin, Compose BOM, Ktor, Room, and Credential Manager versions that build cleanly under JDK 21 and the local Android SDK (`C:\Android\Sdk`).
2. **UI Visual Polish:** Choose Material 3 surface hierarchy, typography scale, spacing, and color tokens for the engineering aesthetic while preserving all required controls from `WORKFLOWS.md`.
3. **Exact Seed Row Values:** Transcribe verified ASME/ASHRAE values for the representative dataset rows and ensure `dataset_metadata` min/max columns match those rows' exact extrema.
4. **Local Deno Execution:** Install `deno` (with user consent if needed) or configure the runner so `backend/supabase/functions/solve/pressure_head_test.ts` can be executed and verified locally.
