# ARCHITECTURE.md — EngiCalc System Architecture & Execution Pipeline

## 1. High-Level Topology
EngiCalc uses a **4-Layer Decoupled Client-Server Architecture** pairing a stateful-cache native Android client with a strictly stateless Supabase backend.

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                      LAYER 1: NATIVE ANDROID CLIENT (Kotlin)                 │
│  ┌──────────────────────┐  ┌────────────────────┐  ┌──────────────────────┐  │
│  │ Jetpack Compose UI   │  │ NetworkObserver    │  │ Room Local DB        │  │
│  │ • 5 Solver Screens   │  │ • ConnectivityMgr  │  │ • CachedTablesEntity │  │
│  │ • Reference Library  │  │ • Online / Offline │  │ • LocalCalcLogEntity │  │
│  │ • Unit Spinners      │  │   StateFlow        │  │   (Capped at 20)     │  │
│  └──────────┬───────────┘  └─────────┬──────────┘  └──────────▲───────────┘  │
└─────────────┼────────────────────────┼────────────────────────┼──────────────┘
              │ HTTPS / JSON + Bearer JWT                       │ Read / Write
              ▼                                                 │
┌──────────────────────────────────────────────────────────────────────────────┐
│                     LAYER 2: API & AUTH GATEWAY (Supabase)                   │
│  • Supabase Auth (Google OAuth 2.0 JWT Verification)                         │
│  • REST Edge Function Endpoints:                                             │
│      POST /v1/solve          -> Closed-form bidirectional evaluation         │
│      POST /v1/interpolate    -> Bounded 1D P-T thermodynamic lookup          │
│      GET  /v1/tables/manifest -> Dataset versions & min/max bounds           │
│      GET  /v1/tables/:slug   -> Normalized reference dataset rows            │
└──────────────────────────────────────┬───────────────────────────────────────┘
                                       │
                                       ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│             LAYER 3: DETERMINISTIC COMPUTATION ENGINE (TypeScript)           │
│  [1] Zod Schema & Physical Guardrail Validation (e.g., rho > 0, A > 0)       │
│  [2] Mixed SI / Imperial Normalization -> Canonical SI Base Units            │
│  [3] Relational Table Parameter Injection / Bounded 1D Linear Interpolation  │
│  [4] Closed-Form Bidirectional Algebraic Evaluation (Exact Target Isolation)  │
│  [5] Output Denormalization + Engineering Audit Trace Assembly               │
└──────────────────────────────────────┬───────────────────────────────────────┘
                                       │ Read-Only SQL (RLS Authenticated)
                                       ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│              LAYER 4: SINGLE SOURCE OF TRUTH (PostgreSQL DB)                 │
│  • dataset_metadata (slug, version, source_standard, min_bound, max_bound)   │
│  • fluid_densities | asme_pipe_schedules | belt_bearing_tolerances           │
│  • saturated_steam_pt | refrigerant_pt | material_yield_strengths            │
│  • fastener_torques | duct_friction  (Zero user tables = Stateless Backend)  │
└──────────────────────────────────────────────────────────────────────────────┘
```

## 2. The Five Closed-Form Calculation Modules

| Module Slug | Sub-Formula Slug | Governing Equation | Solvable Target Variables | Linked Reference Table |
| :--- | :--- | :--- | :--- | :--- |
| `pressure_head` | `unit_scale` | `P_out = P_in` | `P` | None |
| `pressure_head` | `static_head` | `P = rho * g * h` (`g = 9.80665 m/s²`) | `P`, `rho`, `h` | `fluid_densities` (`rho`) |
| `flow_velocity` | `continuity` | `Q = A * v`, `A = (pi * d_inner²) / 4` | `Q`, `v`, `d_inner` | `asme_pipe_schedules` (`d_inner`) |
| `power_torque_rpm` | `shaft_power` | `P = (2 * pi * N * tau) / 60` | `P`, `N`, `tau` | None |
| `power_torque_rpm` | `belt_sheave_ratio` | `N_driven / N_driver = D_driver / D_driven` | `N_driven`, `N_driver`, `D_driver`, `D_driven` | `belt_bearing_tolerances` (reference limits) |
| `heat_transfer` | `temp_scale` | `°C <-> °F <-> K <-> °R` | `T_out` | None |
| `heat_transfer` | `sensible_heat` | `Q = m * cp * delta_T` | `Q`, `m`, `cp`, `delta_T` | `saturated_steam_pt` / `refrigerant_pt` (`T_sat` boundary) |
| `heat_transfer` | `conduction_1d` | `Q = (k * A * delta_T) / d` | `Q`, `k`, `A`, `delta_T`, `d` | `saturated_steam_pt` / `refrigerant_pt` (`T_sat` boundary) |
| `heat_transfer` | `convection_1d` | `Q = h * A * delta_T` | `Q`, `h`, `A`, `delta_T` | `saturated_steam_pt` / `refrigerant_pt` (`T_sat` boundary) |
| `axial_stress_fos` | `axial_stress` | `sigma = F / A` | `sigma`, `F`, `A` | None |
| `axial_stress_fos` | `factor_of_safety` | `FoS = sigma_yield / sigma_working` | `fos`, `sigma_yield`, `sigma_working` | `material_yield_strengths` (`sigma_yield`) |

*Note on Dataset 7:* `fastener_torques` and `duct_friction` are exposed via `/v1/tables/:slug` as searchable, unit-convertible lookup tables in the Android Reference Standards Library without dedicated algebraic solvers.

## 3. Server-Side 5-Stage Computation Pipeline (`POST /v1/solve`)
1. **Structural & Physical Validation:** Verify `target_variable` is valid for the selected `sub_formula`, exactly `N - 1` known inputs are supplied (either as raw numeric + unit or via `injected_record_id`), and strictly positive physical quantities (`rho`, `d_inner`, `A`, `m`, `cp`, `k`, `h`, `d`, `sigma_working`, `K`, `R`) satisfy `> 0`.
2. **Unit Normalization:** Convert all known inputs from their user-selected SI/Imperial units into canonical SI base units using exact conversion factors (e.g., `1 psi = 6894.757293168 Pa`, `1 in = 0.0254 m`, `1 GPM = 6.30901964e-5 m³/s`, `1 hp = 745.69987158 W`).
3. **Relational Lookup / 1D Interpolation:**
   - If `injected_record_id` is passed, query PostgreSQL for that row's canonical SI parameter and attach its citation metadata to the audit trace.
   - If a temperature boundary is requested via P–T saturation lookup, run bounded 1D linear interpolation against `saturated_steam_pt` or `refrigerant_pt` (`y = y1 + ((x - x1) / (x2 - x1)) * (y2 - y1)`).
4. **Closed-Form Evaluation:** Execute the exact algebraic rearrangement isolating `target_variable` in double-precision IEEE 754 floating point.
5. **Denormalization & Response Packaging:** Convert the canonical SI answer into the client's requested `output_unit`, attach the canonical SI value alongside it, and return the complete formula + parameter trace.

## 4. Client-Side Caching & Offline Strategy (Android Room DB)
- **Table Cache (`cached_reference_tables`):** On login (when online), Android fetches `GET /v1/tables/manifest`. Any dataset whose `version` differs from the local Room copy—or any dataset opened by the user—is cached locally as serialized JSON rows + bounds metadata.
- **Recent History Ring Buffer (`local_calculation_logs`):** Every successful `200 OK` response from `/v1/solve` or `/v1/interpolate` is inserted into Room DB. A SQL trigger/query prunes rows older than the **20 most recent entries** (`DELETE FROM local_calculation_logs WHERE id NOT IN (SELECT id FROM local_calculation_logs ORDER BY created_at DESC LIMIT 20)`).
- **Offline Guard:** `NetworkObserver` exposes `StateFlow<Boolean> isOnline`. When `false`, solver screens display an amber **Offline Read-Only Mode** banner and disable the `Calculate` button while keeping the Reference Standards Library and Recent Calculations fully usable.
