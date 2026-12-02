# API-CONTRACTS.md — RESTful JSON API Specification (v1)

All endpoints require `Authorization: Bearer <supabase_access_token>` and `Content-Type: application/json`.

---

## 1. `POST /v1/solve` — Closed-Form Bidirectional Solver

### Request Payload
```json
{
  "module": "flow_velocity",
  "sub_formula": "continuity",
  "target_variable": "v",
  "output_unit": "m/s",
  "inputs": {
    "Q": {
      "value": 250.0,
      "unit": "GPM"
    }
  },
  "injected_reference": {
    "table_slug": "asme_pipe_schedules",
    "record_id": "7f3c9d12-4b8e-4a1c-9e2a-112233445566",
    "parameter_key": "inner_diameter_mm"
  }
}
```

### Success Response (`200 OK`)
```json
{
  "status": "ok",
  "module": "flow_velocity",
  "sub_formula": "continuity",
  "result": {
    "variable": "v",
    "value": 1.9204,
    "unit": "m/s",
    "canonical_si": {
      "value": 1.9204,
      "unit": "m/s"
    },
    "alternate_display": {
      "value": 6.3005,
      "unit": "ft/s"
    }
  },
  "audit_trace": {
    "governing_equation": "v = Q / (pi * d_inner^2 / 4)",
    "normalized_si_inputs": {
      "Q": { "value": 0.0157725, "unit": "m^3/s" },
      "d_inner": { "value": 0.10226, "unit": "m" },
      "A": { "value": 0.0082130, "unit": "m^2" }
    },
    "injected_reference": {
      "table_slug": "asme_pipe_schedules",
      "record_id": "7f3c9d12-4b8e-4a1c-9e2a-112233445566",
      "label": "4\" Sch 40 (ID: 102.26 mm)",
      "source_standard": "ASME B36.10M"
    }
  }
}
```

---

## 2. `POST /v1/interpolate` — Bounded 1D Thermodynamic P–T Lookup

### Request Payload
```json
{
  "table_slug": "saturated_steam_pt",
  "refrigerant_code": null,
  "known_axis": "temp_c",
  "input_value": 143.5,
  "input_unit": "C",
  "output_unit": "kPa"
}
```
*(For `refrigerant_pt`, set `"refrigerant_code": "R-134a"` or `"R-410A"`.)*

### Success Response (`200 OK`)
```json
{
  "status": "ok",
  "table_slug": "saturated_steam_pt",
  "interpolation_method": "BOUNDED_1D_LINEAR",
  "is_exact_table_hit": false,
  "result": {
    "target_axis": "pressure_kpa",
    "value": 399.435,
    "unit": "kPa",
    "canonical_si": {
      "value": 399435.0,
      "unit": "Pa"
    }
  },
  "bounding_rows": {
    "lower": { "temp_c": 140.0, "pressure_kpa": 361.53 },
    "upper": { "temp_c": 145.0, "pressure_kpa": 415.68 }
  },
  "bounds_metadata": {
    "min_temp_c": 0.01,
    "max_temp_c": 373.95,
    "source_standard": "ASME Steam Tables"
  }
}
```

### Out-of-Bounds Rejection (`422 Unprocessable Entity`)
```json
{
  "status": "error",
  "error_code": "OUT_OF_TABLE_BOUNDS",
  "message": "Input temperature 400.0 °C exceeds curated saturated_steam_pt bounds [0.01 °C, 373.95 °C]. Extrapolation is disabled.",
  "bounds": {
    "min": 0.01,
    "max": 373.95,
    "unit": "C"
  }
}
```

---

## 3. `GET /v1/tables/manifest` & `GET /v1/tables/:slug`

- `GET /v1/tables/manifest`: Returns all rows of `dataset_metadata` so the Android app can check `version` integers against its Room cache on startup.
- `GET /v1/tables/:slug`: Returns `{ "metadata": { ... }, "rows": [ ... ] }` for any valid slug (`fluid_densities`, `asme_pipe_schedules`, `saturated_steam_pt`, `refrigerant_pt`, `belt_bearing_tolerances`, `material_yield_strengths`, `fastener_torques`, `duct_friction`). Supports optional `?unit_system=si|imperial` query parameter when online.

---

## 4. Standardized Error Codes

| HTTP Status | `error_code` | Trigger Condition |
| :--- | :--- | :--- |
| `400` | `INVALID_PAYLOAD` | Missing required fields, unknown module/sub-formula, or unsupported unit string. |
| `401` | `UNAUTHORIZED` | Missing or expired Supabase JWT. |
| `404` | `REFERENCE_RECORD_NOT_FOUND` | `injected_reference.record_id` or `:slug` does not exist in PostgreSQL. |
| `422` | `OUT_OF_TABLE_BOUNDS` | 1D interpolation input falls below `min_bound` or above `max_bound`. |
| `422` | `PHYSICAL_CONSTRAINT_VIOLATION` | Zero or negative value supplied for strictly positive quantities (`rho`, `A`, `d_inner`, `K`, etc.). |
