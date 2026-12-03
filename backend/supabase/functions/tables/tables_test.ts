import { assertEquals } from "@std/assert";
import { createTablesHandler, type TableRepository } from "./handler.ts";

const mockRepo: TableRepository = {
  listManifest() {
    return Promise.resolve([
      {
        slug: "fluid_densities",
        display_name: "Standard Fluid Densities",
        category_number: 1,
        linked_module: "pressure_head",
        source_standard: "ASHRAE Fundamentals",
        version: 1,
        supports_interpolation: false,
        min_temp_c: null,
        max_temp_c: null,
        min_pressure_kpa: null,
        max_pressure_kpa: null,
        updated_at: "2026-12-01T00:00:00Z",
      },
    ]);
  },
  getTableBySlug(slug: string) {
    if (slug !== "fluid_densities") return Promise.resolve(null);
    return Promise.resolve({
      metadata: {
        slug: "fluid_densities",
        display_name: "Standard Fluid Densities",
        category_number: 1,
        linked_module: "pressure_head",
        source_standard: "ASHRAE Fundamentals",
        version: 1,
        supports_interpolation: false,
        min_temp_c: null,
        max_temp_c: null,
        min_pressure_kpa: null,
        max_pressure_kpa: null,
        updated_at: "2026-12-01T00:00:00Z",
      },
      rows: [
        {
          id: "11111111-1111-4111-8111-111111111111",
          fluid_name: "Water (Fresh)",
          condition_label: "Liquid at 20°C, 1 atm",
          density_kg_m3: 998.2,
          specific_gravity: 0.9982,
          source_standard: "ASHRAE Fundamentals",
        },
      ],
    });
  },
};

const authOk = (_req: Request) =>
  Promise.resolve({
    userId: "user-123",
    repo: mockRepo,
  });

const authFail = (_req: Request) => Promise.resolve(null);

Deno.test("tables: GET /v1/tables/manifest returns dataset_metadata array", async () => {
  const handler = createTablesHandler({ authenticate: authOk });
  const res = await handler(
    new Request("https://example.supabase.co/v1/tables/manifest", {
      headers: { Authorization: "Bearer valid-jwt" },
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(Array.isArray(body), true);
  assertEquals(body.length, 1);
  assertEquals(body[0].slug, "fluid_densities");
});

Deno.test("tables: GET /tables/:slug supports stripped Supabase path and returns metadata + rows", async () => {
  const handler = createTablesHandler({ authenticate: authOk });
  const res = await handler(
    new Request("https://example.supabase.co/tables/fluid_densities", {
      headers: { Authorization: "Bearer valid-jwt" },
    }),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  assertEquals(body.metadata.slug, "fluid_densities");
  assertEquals(body.rows.length, 1);
  assertEquals(body.rows[0].density_kg_m3, 998.2);
});

Deno.test("tables: GET /v1/tables/:slug?unit_system=imperial converts row densities server-side", async () => {
  const handler = createTablesHandler({ authenticate: authOk });
  const res = await handler(
    new Request(
      "https://example.supabase.co/v1/tables/fluid_densities?unit_system=imperial",
      { headers: { Authorization: "Bearer valid-jwt" } },
    ),
  );
  assertEquals(res.status, 200);
  const body = await res.json();
  const imperial = body.rows[0].density_lb_ft3;
  assertEquals(typeof imperial, "number");
  assertEquals(Math.abs(imperial - 62.3156) < 0.01, true);
});

Deno.test("tables: unknown slug returns 404 REFERENCE_RECORD_NOT_FOUND", async () => {
  const handler = createTablesHandler({ authenticate: authOk });
  const res = await handler(
    new Request("https://example.supabase.co/v1/tables/nonexistent", {
      headers: { Authorization: "Bearer valid-jwt" },
    }),
  );
  assertEquals(res.status, 404);
  const body = await res.json();
  assertEquals(body.status, "error");
  assertEquals(body.error_code, "REFERENCE_RECORD_NOT_FOUND");
});

Deno.test("tables: missing or invalid JWT returns 401 UNAUTHORIZED", async () => {
  const handler = createTablesHandler({ authenticate: authFail });
  const res = await handler(
    new Request("https://example.supabase.co/v1/tables/manifest"),
  );
  assertEquals(res.status, 401);
  const body = await res.json();
  assertEquals(body.error_code, "UNAUTHORIZED");
});
