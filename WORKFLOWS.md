# WORKFLOWS.md — End-to-End UX & State Transition Flows

## 1. Screen Navigation Graph (Jetpack Compose)
```text
[Splash / Session Gate]
   ├── Unauthenticated (Online)  ──> [Google OAuth 2.0 Sign-In Screen] ──┐
   └── Valid Cached JWT (Online or Offline) ─────────────────────────────┼──> [Home Dashboard]
                                                                                ├──> [Solver Screen (Modules 1–5)]
                                                                                │       └──> [Table Picker Bottom Sheet]
                                                                                ├──> [1D P–T Interpolation Screen]
                                                                                ├──> [Reference Standards Library]
                                                                                │       └──> [Table Detail + Unit Toggle]
                                                                                └──> [Recent Calculations Drawer (Last 20)]
```

## 2. Core User Flows

### Flow A: App Launch & Cache Synchronization
1. App checks Supabase Auth persisted session on device.
2. If session exists, navigate directly to **Home Dashboard** (works both online and offline).
3. If `isOnline == true`, silently call `GET /v1/tables/manifest`:
   - Compare remote `version` against Room `cached_reference_tables.version`.
   - Re-fetch and update any stale cached table in the background.

### Flow B: Lookup-to-Solve Workflow (Online Happy Path)
1. Engineer selects a calculation module on **Home Dashboard** (e.g., *Flow Rate & Velocity*).
2. If a module has multiple sub-formulas (Modules 1, 3, 4, 5), engineer selects the sub-formula tab.
3. Engineer taps the radio target (`SOLVE FOR`) next to the unknown variable (e.g., `v`).
4. For a table-linked parameter (e.g., Pipe Inner Diameter), engineer taps **Select from Table**, searches the modal sheet (e.g., `4" Sch 40`), and confirms selection—locking the field with a verified standard chip.
5. Engineer enters remaining known values with mixed SI/Imperial unit dropdowns and selects the desired `output_unit`.
6. Engineer taps **Calculate** -> POST `/v1/solve`.
7. Result card renders primary result, canonical SI value, alternate unit conversion, and expandable **Engineering Audit Trace**.
8. Result is automatically saved to Room `local_calculation_logs` (pruning entries beyond 20).

### Flow C: Bounded 1D Interpolation & Guardrail Alert
1. Engineer opens **Saturated Steam / Refrigerant P–T Lookup** (or triggers it inside Module 4 to populate `ΔT`).
2. Engineer selects fluid (`Steam`, `R-134a`, or `R-410A`), axis (`Temperature` or `Pressure`), and enters value.
3. Server executes bounded 1D linear interpolation:
   - **Within bounds:** Displays interpolated result + lower/upper bounding table rows.
   - **Out of bounds (`422`):** Displays an inline amber/red guardrail banner showing the exact allowed `[min, max]` range from `dataset_metadata`.

### Flow D: Intermittent Connectivity / Basement Mode (Offline)
1. `ConnectivityManager` detects loss of internet -> `isOnline` emits `false`.
2. Top app bar badge transitions from green **Cloud Connected** to amber **Offline Mode (Read-Only Cache)**.
3. On any Solver or Interpolation screen:
   - Input fields remain editable so the engineer can stage values, but the **Calculate** button shows a lock icon and disabled state with helper text: *"Internet required for verified server computation."*
4. Engineer opens **Reference Standards Library** or **Recent Calculations**:
   - All previously cached reference tables and up to 20 recent local results load instantaneously from Room DB.
