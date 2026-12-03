import { assert, assertEquals } from "@std/assert";
import {
  createInterpolateHandler,
  type InterpolateRepository,
  type InterpolationAxisRow,
  type InterpolationMetadata,
} from "./handler.ts";

const STEAM_METADATA: InterpolationMetadata = {
  slug: "saturated_steam_pt",
  source_standard: "ASME Steam Tables",
  supports_interpolation: true,
  min_temp_c: 0.01,
  max_temp_c: 373.95,
  min_pressure_kpa: 0.6117,
  max_pressure_kpa: 22064.0,
};

const STEAM_ROWS: InterpolationAxisRow[] = [
  { temp_c: 0.01, pressure_kpa: 0.6117 },
  { temp_c: 50.0, pressure_kpa: 12.352 },
  { temp_c: 100.0, pressure_kpa: 101.325 },
  { temp_c: 140.0, pressure_kpa: 361.53 },
  { temp_c: 145.0, pressure_kpa: 415.68 },
  { temp_c: 150.0, pressure_kpa: 476.16 },
  { temp_c: 200.0, pressure_kpa: 1554.9 },
  { temp_c: 373.95, pressure_kpa: 22064.0 },
];

const REFRIGERANT_METADATA: InterpolationMetadata = {
  slug: "refrigerant_pt",
  source_standard: "ASHRAE Fundamentals",
  supports_interpolation: true,
  min_temp_c: -40.0,
  max_temp_c: 100.0,
  min_pressure_kpa: 51.2,
  max_pressure_kpa: 4000.0,
};

// Deliberately overlapping temperatures but very different pressures so that a
// test can prove the refrigerant_code filter is applied rather than merging codes.
const REFRIGERANT_ROWS: InterpolationAxisRow[] = [
  { temp_c: -40.0, pressure_kpa: 51.2 },
  { temp_c: -20.0, pressure_kpa: 76.7 },
  { temp_c: 0.0, pressure_kpa: 243.0 },
];

const R410A_ROWS: InterpolationAxisRow[] = [
  { temp_c: -40.0, pressure_kpa: 105.0 },
  { temp_c: 0.0, pressure_kpa: 500.0 },
];

const FLUID_METADATA: InterpolationMetadata = {
  slug: "fluid_densities",
  source_standard: "ASHRAE Fundamentals",
  supports_interpolation: false,
  min_temp_c: null,
  max_temp_c: null,
  min_pressure_kpa: null,
  max_pressure_kpa: null,
};

function makeRepo(): InterpolateRepository {
  return {
    getMetadata(slug: string) {
      if (slug === "saturated_steam_pt") return Promise.resolve(STEAM_METADATA);
      if (slug === "refrigerant_pt") {
        return Promise.resolve(REFRIGERANT_METADATA);
      }
      if (slug === "fluid_densities") return Promise.resolve(FLUID_METADATA);
      return Promise.resolve(null);
    },
    getRows(slug: string, refrigerantCode: string | null) {
      if (slug === "saturated_steam_pt") return Promise.resolve(STEAM_ROWS);
      if (slug === "refrigerant_pt") {
        if (refrigerantCode === "R-410A") return Promise.resolve(R410A_ROWS);
        if (refrigerantCode === "R-134a") {
          return Promise.resolve(REFRIGERANT_ROWS);
        }
        return Promise.resolve([]);
      }
      return Promise.resolve([]);
    },
  };
}

const authOk = (_req: Request) =>
  Promise.resolve({ userId: "user-123", repo: makeRepo() });
const authFail = (_req: Request) => Promise.resolve(null);

function post(body: unknown): Request {
  return new Request("https://example.supabase.co/v1/interpolate", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: "Bearer valid-jwt",
    },
    body: JSON.stringify(body),
  });
}

function closeTo(
  actual: number,
  expected: number,
  tolerancePct = 0.01,
): boolean {
  if (!Number.isFinite(actual)) return false;
  const denom = Math.abs(expected) < Number.EPSILON ? 1 : Math.abs(expected);
  return (Math.abs(actual - expected) / denom) * 100 <= tolerancePct;
}

Deno.test("interpolate: bounded 1D linear interpolation between bracketing steam rows", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      refrigerant_code: null,
      known_axis: "temp_c",
      input_value: 143.5,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.status, "ok");
  assertEquals(body.table_slug, "saturated_steam_pt");
  assertEquals(body.interpolation_method, "BOUNDED_1D_LINEAR");
  assertEquals(body.is_exact_table_hit, false);
  assertEquals(body.result.target_axis, "pressure_kpa");
  assertEquals(body.result.unit, "kPa");
  assert(
    closeTo(body.result.value, 399.435),
    `expected 399.435, got ${body.result.value}`,
  );
  assertEquals(body.result.canonical_si.unit, "Pa");
  assert(closeTo(body.result.canonical_si.value, 399435.0));
  assertEquals(body.bounding_rows.lower.temp_c, 140.0);
  assertEquals(body.bounding_rows.upper.temp_c, 145.0);
  assertEquals(body.bounds_metadata.source_standard, "ASME Steam Tables");
  assertEquals(body.bounds_metadata.min_temp_c, 0.01);
  assertEquals(body.bounds_metadata.max_temp_c, 373.95);
});

Deno.test("interpolate: exact table hit reports is_exact_table_hit true and no bracketing", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "temp_c",
      input_value: 100.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.is_exact_table_hit, true);
  assert(closeTo(body.result.value, 101.325));
  assertEquals(body.bounding_rows.lower.temp_c, 100.0);
  assertEquals(body.bounding_rows.upper.temp_c, 100.0);
});

Deno.test("interpolate: reverse axis interpolates temperature from pressure", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "pressure_kpa",
      input_value: 399.435,
      input_unit: "kPa",
      output_unit: "C",
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.result.target_axis, "temp_c");
  assertEquals(body.result.unit, "C");
  assert(
    closeTo(body.result.value, 143.5),
    `expected 143.5, got ${body.result.value}`,
  );
  assertEquals(body.result.canonical_si.unit, "K");
  assert(closeTo(body.result.canonical_si.value, 416.65));
});

Deno.test("interpolate: input unit is normalized before lookup (212 F == 100 C)", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "temp_c",
      input_value: 212.0,
      input_unit: "F",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.is_exact_table_hit, true);
  assert(closeTo(body.result.value, 101.325));
});

Deno.test("interpolate: output unit is converted from canonical pressure", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "temp_c",
      input_value: 100.0,
      input_unit: "C",
      output_unit: "psi",
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.result.unit, "psi");
  // 101.325 kPa -> 14.6959 psi
  assert(closeTo(body.result.value, 14.6959, 0.01), `got ${body.result.value}`);
});

Deno.test("interpolate: out-of-bounds temperature returns 422 OUT_OF_TABLE_BOUNDS with bounds", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "temp_c",
      input_value: 400.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 422);
  const body = await res.json();
  assertEquals(body.status, "error");
  assertEquals(body.error_code, "OUT_OF_TABLE_BOUNDS");
  assertEquals(body.bounds.min, 0.01);
  assertEquals(body.bounds.max, 373.95);
  assertEquals(body.bounds.unit, "C");
});

Deno.test("interpolate: below-minimum input also returns 422", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "temp_c",
      input_value: -5.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 422);
  const body = await res.json();
  assertEquals(body.error_code, "OUT_OF_TABLE_BOUNDS");
});

Deno.test("interpolate: refrigerant_pt requires a refrigerant_code", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "refrigerant_pt",
      known_axis: "temp_c",
      input_value: -30.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 400);
  const body = await res.json();
  assertEquals(body.error_code, "INVALID_PAYLOAD");
});

Deno.test("interpolate: refrigerant_code filter selects the correct pressure series", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });

  const r134a = await handler(
    post({
      table_slug: "refrigerant_pt",
      refrigerant_code: "R-134a",
      known_axis: "temp_c",
      input_value: -30.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(r134a.status, 200);
  const r134aBody = await r134a.json();
  // between -40C (51.2) and -20C (76.7) -> midpoint 63.95
  assert(
    closeTo(r134aBody.result.value, 63.95),
    `got ${r134aBody.result.value}`,
  );

  const r410a = await handler(
    post({
      table_slug: "refrigerant_pt",
      refrigerant_code: "R-410A",
      known_axis: "temp_c",
      input_value: -30.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(r410a.status, 200);
  const r410aBody = await r410a.json();
  // between -40C (105) and 0C (500) -> 105 + (10/40)*395 = 203.75
  assert(
    closeTo(r410aBody.result.value, 203.75),
    `got ${r410aBody.result.value}`,
  );
});

Deno.test("interpolate: non-interpolatable table is rejected with 400", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "fluid_densities",
      known_axis: "temp_c",
      input_value: 20.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 400);
  const body = await res.json();
  assertEquals(body.error_code, "INVALID_PAYLOAD");
});

Deno.test("interpolate: unknown table slug returns 404 REFERENCE_RECORD_NOT_FOUND", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "does_not_exist",
      known_axis: "temp_c",
      input_value: 20.0,
      input_unit: "C",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 404);
  const body = await res.json();
  assertEquals(body.error_code, "REFERENCE_RECORD_NOT_FOUND");
});

Deno.test("interpolate: unsupported input unit returns 400", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    post({
      table_slug: "saturated_steam_pt",
      known_axis: "temp_c",
      input_value: 100.0,
      input_unit: "furlongs",
      output_unit: "kPa",
    }),
  );
  assertEquals(res.status, 400);
  const body = await res.json();
  assertEquals(body.error_code, "INVALID_PAYLOAD");
});

Deno.test("interpolate: malformed JSON body returns 400", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    new Request("https://example.supabase.co/v1/interpolate", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer valid-jwt",
      },
      body: "{not json",
    }),
  );
  assertEquals(res.status, 400);
  const body = await res.json();
  assertEquals(body.error_code, "INVALID_PAYLOAD");
});

Deno.test("interpolate: missing JWT returns 401 UNAUTHORIZED", async () => {
  const handler = createInterpolateHandler({ authenticate: authFail });
  const res = await handler(
    new Request("https://example.supabase.co/v1/interpolate", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: "{}",
    }),
  );
  assertEquals(res.status, 401);
  const body = await res.json();
  assertEquals(body.error_code, "UNAUTHORIZED");
});

Deno.test("interpolate: OPTIONS preflight returns 204", async () => {
  const handler = createInterpolateHandler({ authenticate: authOk });
  const res = await handler(
    new Request("https://example.supabase.co/v1/interpolate", {
      method: "OPTIONS",
    }),
  );
  assertEquals(res.status, 204);
});
