import { assertEquals } from "@std/assert";
import { createSolveHandler, type ReferenceLookup } from "./handler.ts";

const WATER_20C_ID = "11111111-1111-4111-8111-111111111111";

function assertWithinTolerance(
  actual: number,
  expected: number,
  toleranceFraction = 0.0001,
) {
  const relError = Math.abs(actual - expected) / Math.abs(expected);
  assertEquals(
    relError <= toleranceFraction,
    true,
    `Expected ${actual} to be within ±${
      toleranceFraction * 100
    }% of ${expected} (relError=${relError})`,
  );
}

const mockLookup: ReferenceLookup = {
  fetchFluidDensityById(recordId: string) {
    if (recordId !== WATER_20C_ID) return Promise.resolve(null);
    return Promise.resolve({
      id: WATER_20C_ID,
      fluid_name: "Water (Fresh)",
      condition_label: "Liquid at 20°C, 1 atm",
      density_kg_m3: 998.2,
      specific_gravity: 0.9982,
      source_standard: "ASHRAE Fundamentals",
    });
  },
};

const authOk = (_req: Request) =>
  Promise.resolve({
    userId: "user-123",
    lookup: mockLookup,
  });

const authFail = (_req: Request) => Promise.resolve(null);

function makePost(path: string, payload: unknown, withAuth = true): Request {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
  };
  if (withAuth) headers["Authorization"] = "Bearer valid-jwt";
  return new Request(`https://example.supabase.co${path}`, {
    method: "POST",
    headers,
    body: JSON.stringify(payload),
  });
}

Deno.test("solve pressure_head unit_scale: converts kPa to psi within ±0.01%", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "unit_scale",
    target_variable: "P",
    output_unit: "psi",
    inputs: {
      P: { value: 100.0, unit: "kPa" },
    },
  }));
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.status, "ok");
  assertEquals(body.result.variable, "P");
  assertEquals(body.result.unit, "psi");
  assertWithinTolerance(body.result.value, 14.50377377);
  assertWithinTolerance(body.result.canonical_si.value, 100000.0);
  assertEquals(body.result.canonical_si.unit, "Pa");
  assertEquals(body.result.alternate_display.unit, "kPa");
  assertEquals(body.audit_trace.governing_equation, "P_out = P_in");
});

Deno.test("solve pressure_head static_head: solves P using injected fluid_densities reference", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "P",
    output_unit: "kPa",
    inputs: {
      h: { value: 10.0, unit: "m" },
    },
    injected_reference: {
      table_slug: "fluid_densities",
      record_id: WATER_20C_ID,
      parameter_key: "density_kg_m3",
    },
  }));
  assertEquals(res.status, 200);
  const body = await res.json();
  // P = 998.2 * 9.80665 * 10 = 97889.9783 Pa = 97.8899783 kPa
  assertWithinTolerance(body.result.value, 97.8899783);
  assertEquals(body.result.alternate_display.unit, "psi");
  assertWithinTolerance(body.result.alternate_display.value, 14.19774);
  assertEquals(body.audit_trace.injected_reference.record_id, WATER_20C_ID);
  assertEquals(
    body.audit_trace.injected_reference.source_standard,
    "ASHRAE Fundamentals",
  );
});

Deno.test("solve pressure_head static_head: solves P with mixed Imperial inputs (lb/ft^3, ft -> psi)", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "P",
    output_unit: "psi",
    inputs: {
      rho: { value: 62.4, unit: "lb/ft^3" },
      h: { value: 30.0, unit: "ft" },
    },
  }));
  assertEquals(res.status, 200);
  const body = await res.json();
  // 62.4 lb/ft^3 * 30 ft * (g / g_c) = 1872 lb/ft^2 = 13.000 psi
  assertWithinTolerance(body.result.value, 13.0);
  assertEquals(body.result.alternate_display.unit, "kPa");
});

Deno.test("solve pressure_head static_head: solves h using bar, injected rho, output ft", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "h",
    output_unit: "ft",
    inputs: {
      P: { value: 2.0, unit: "bar" },
    },
    injected_reference: {
      table_slug: "fluid_densities",
      record_id: WATER_20C_ID,
      parameter_key: "density_kg_m3",
    },
  }));
  assertEquals(res.status, 200);
  const body = await res.json();
  // h = 200000 / (998.2 * 9.80665) = 20.431103 m = 67.031178 ft
  assertWithinTolerance(body.result.canonical_si.value, 20.431103);
  assertWithinTolerance(body.result.value, 67.031178);
  assertEquals(body.result.alternate_display.unit, "m");
});

Deno.test("solve pressure_head static_head: solves rho using psi and m -> lb/ft^3", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "rho",
    output_unit: "lb/ft^3",
    inputs: {
      P: { value: 14.205, unit: "psi" },
      h: { value: 10.0, unit: "m" },
    },
  }));
  assertEquals(res.status, 200);
  const body = await res.json();
  // P = 97939.727 Pa -> rho = 998.707 kg/m^3 -> 62.3472 lb/ft^3
  assertWithinTolerance(body.result.canonical_si.value, 998.707);
  assertWithinTolerance(body.result.value, 62.3472);
  assertEquals(body.result.alternate_display.unit, "kg/m^3");
});

Deno.test("solve pressure_head: rejects both manual rho and injected_reference with 400 INVALID_PAYLOAD", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "P",
    output_unit: "kPa",
    inputs: {
      rho: { value: 1000, unit: "kg/m^3" },
      h: { value: 10, unit: "m" },
    },
    injected_reference: {
      table_slug: "fluid_densities",
      record_id: WATER_20C_ID,
      parameter_key: "density_kg_m3",
    },
  }));
  assertEquals(res.status, 400);
  const body = await res.json();
  assertEquals(body.error_code, "INVALID_PAYLOAD");
});

Deno.test("solve pressure_head: rejects unknown injected record_id with 404 REFERENCE_RECORD_NOT_FOUND", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "P",
    output_unit: "kPa",
    inputs: {
      h: { value: 10, unit: "m" },
    },
    injected_reference: {
      table_slug: "fluid_densities",
      record_id: "99999999-9999-4999-8999-999999999999",
      parameter_key: "density_kg_m3",
    },
  }));
  assertEquals(res.status, 404);
  const body = await res.json();
  assertEquals(body.error_code, "REFERENCE_RECORD_NOT_FOUND");
});

Deno.test("solve pressure_head: rejects non-positive rho/h/P with 422 PHYSICAL_CONSTRAINT_VIOLATION", async () => {
  const handler = createSolveHandler({ authenticate: authOk });
  const res = await handler(makePost("/v1/solve", {
    module: "pressure_head",
    sub_formula: "static_head",
    target_variable: "P",
    output_unit: "kPa",
    inputs: {
      rho: { value: -5, unit: "kg/m^3" },
      h: { value: 10, unit: "m" },
    },
  }));
  assertEquals(res.status, 422);
  const body = await res.json();
  assertEquals(body.error_code, "PHYSICAL_CONSTRAINT_VIOLATION");
});

Deno.test("solve: rejects missing JWT with 401 UNAUTHORIZED", async () => {
  const handler = createSolveHandler({ authenticate: authFail });
  const res = await handler(makePost("/v1/solve", {}, false));
  assertEquals(res.status, 401);
  const body = await res.json();
  assertEquals(body.error_code, "UNAUTHORIZED");
});
