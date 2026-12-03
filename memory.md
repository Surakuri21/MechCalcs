# Memory — EngiCalc

## Key Facts & Conventions

### Project Identity
- **Name:** EngiCalc
- **Full Title:** A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations
- **Type:** Thesis project / Native Android app + Supabase backend
- **Owner:** Adrian Carl Caerlang (Surakuri)
- **Workspace:** `C:\Users\Adrian Carl Caerlang\Workspace\EngiCalc\`
- **KOS Link:** `C:\Users\Adrian Carl Caerlang\KOS Command Center\02 - Projects\Active\EngiCalc\`

### Git & Branching
- **Repo:** Initialized at workspace root
- **Main branch:** `main` (only branch currently)
- **Convention:** Feature branches for each module vertical slice (e.g., `feat/pressure-head`, `feat/flow-velocity`)
- **Commit style:** Conventional commits (`feat:`, `fix:`, `docs:`, `test:`, `refactor:`)

### Documentation Hierarchy (Source of Truth)
1. `AGENT.md` — Autonomous engineering rules & hard delimitations
2. `ARCHITECTURE.md` — 4-layer topology, modules, pipeline, caching
3. `SCHEMA.md` — PostgreSQL DDL, Room entities, dataset mapping
4. `API-CONTRACTS.md` — Canonical REST JSON schemas, error codes
5. `WORKFLOWS.md` — Navigation graph, UX flows, screen states
6. `handoff.md` — Current project state (in workspace root, mirrored to KOS)

### Contract-First Sync Protocol
**Any API change requires simultaneous update to:**
1. `API-CONTRACTS.md` (canonical)
2. TypeScript Zod schemas in `backend/supabase/functions/`
3. Kotlin `@Serializable` DTOs in `android/app/src/main/java/com/scc/engicalc/data/remote/dto/`

### Unit System
- **Internal (Server + Audit Trace):** Canonical SI base units only
- **User-facing (Android):** SI or Imperial per-user preference
- **Conversion:** Exact factors in `backend/supabase/functions/_shared/units.ts`
- **Temperature:** Affine transforms only (°C↔K, °F↔°R, °R→K ×5/9)

### Standard Constants
- `g = 9.80665 m/s²` (standard gravity, exact)
- `π = Math.PI` (double precision)
- All physical quantities strictly positive validated at pipeline Stage 1

### Error Codes (Canonical)
| Code | HTTP | Trigger |
|------|------|---------|
| `INVALID_PAYLOAD` | 400 | Missing fields, unknown module/sub-formula, unsupported unit |
| `UNAUTHORIZED` | 401 | Missing/expired JWT |
| `REFERENCE_RECORD_NOT_FOUND` | 404 | Invalid `injected_reference.record_id` or `:slug` |
| `OUT_OF_TABLE_BOUNDS` | 422 | Interpolation input outside `min_bound`/`max_bound` |
| `PHYSICAL_CONSTRAINT_VIOLATION` | 422 | Zero/negative for strictly positive quantities |

### Testing Standards
- **Backend:** Deno tests (`*_test.ts`) — ±0.01% tolerance vs ASME/ASHRAE textbook examples
- **Android:** JUnit (ViewModels, Repository), Compose UI tests (screens, offline states)
- **Contract:** Future CI check for `API-CONTRACTS.md` ↔ TypeScript ↔ Kotlin alignment

### Supabase Configuration
- **Project URL:** https://uozygqewldlcxngmwosr.supabase.co
- **Project Ref:** `uozygqewldlcxngmwosr`
- **Edge Functions:** `solve`, `tables`, `interpolate`
- **Auth:** Google OAuth 2.0 only
- **RLS:** All tables `ENABLE ROW LEVEL SECURITY` + `FOR SELECT TO authenticated USING (true)`
- **Migrations:** `001_initial_schema.sql`, `002_seed_standards.sql` (ready to apply)

### Android Conventions
- **Package:** `com.scc.engicalc`
- **Architecture:** MVVM + Repository pattern + Hilt DI
- **Navigation:** Compose Navigation (`NavHost`, `NavController`)
- **State:** `StateFlow` / `MutableStateFlow` in ViewModels, `collectAsStateWithLifecycle()`
- **Coroutines:** `viewModelScope` for lifecycle-aware async
- **Serialization:** Kotlinx Serialization (`@Serializable` DTOs)
- **Database:** Room with `AutoMigration` (export schema to `schemas/`)
- **Theming:** Material 3 + `Theme.kt` with dynamic color support

### File Naming Patterns
| Type | Pattern | Example |
|------|---------|---------|
| Edge Function handler | `<endpoint>/handler.ts` | `solve/handler.ts` |
| Module solver | `<endpoint>/<module>.ts` | `solve/pressure_head.ts` |
| Shared utility | `_shared/<name>.ts` | `_shared/units.ts` |
| Test file | `<source>_test.ts` | `pressure_head_test.ts` |
| Kotlin DTO | `<feature>Dto.kt` | `SolveRequestDto.kt` |
| Room Entity | `<Name>Entity.kt` | `CachedReferenceTableEntity.kt` |
| DAO | `<Name>Dao.kt` | `CachedReferenceTableDao.kt` |
| Repository | `<Name>Repository.kt` | `EngiCalcRepository.kt` |
| ViewModel | `<Screen>ViewModel.kt` | `PressureHeadViewModel.kt` |
| Compose Screen | `<Name>Screen.kt` | `PressureHeadScreen.kt` |

### Thesis Delimitations (Hard Constraints — Never Violate)
1. **Zero server-side user state** — No user tables, logs, profiles, passwords in PostgreSQL
2. **Single Source of Truth on Server** — All computation in Edge Functions only
3. **Read-Only Offline Cache** — Offline: cached tables + 20 local calcs; no offline solve, no sync queues
4. **No Extrapolation** — Interpolation bounds checked; 422 on out-of-range
5. **Strict Scope** — Only 5 modules, 11 sub-formulas, 7 datasets (8 tables); no 2D, cycles, FEA, CFD, CAD

### Current Blockers
1. **Supabase project not provisioned** — Must create project, apply migrations, deploy functions
2. **`/v1/interpolate` not implemented** — Stub only; blocks Phase 2 gate
3. **Android `EngiCalcRepositoryImpl` incomplete** — Stubs for all three endpoints

### Useful Commands Reference

**Backend (from `backend/supabase/`):**
```bash
# Run Deno tests
deno test --allow-net --allow-env functions/solve/pressure_head_test.ts
deno test --allow-net --allow-env functions/tables/tables_test.ts

# Supabase CLI (when project exists)
supabase db push --file migrations/001_initial_schema.sql
supabase db push --file migrations/002_seed_standards.sql
supabase functions deploy solve --project-ref uozygqewldlcxngmwosr
supabase functions deploy tables --project-ref uozygqewldlcxngmwosr
supabase functions deploy interpolate --project-ref uozygqewldlcxngmwosr
```

**Android (from `android/`):**
```bash
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
./gradlew :app:testDebugUnitTest
```

**Verification Checks (Phase 2 Gate):**
- `SELECT COUNT(*) FROM fluid_densities;` → 15+ rows
- Edge Functions `solve`, `tables` return 200 with valid JWT
- `/v1/interpolate` implemented, tested, deployed
- `EngiCalcRepositoryImpl` complete for all endpoints
- `PressureHeadScreen` → live solve → Room log → Drawer shows entry
- Offline: Calculate disabled, banner visible, Reference + History work
- Gradle build, lint, test all pass

### Related KOS Files
- `PROJECT-CONTEXT.md` — Full project overview & architecture
- `PHASES.md` — 4-phase build protocol with task tracking
- `DECISIONS.md` — 15 ADRs + pending decisions
- `handoff.md` — Current state & next actions (mirrored from workspace)