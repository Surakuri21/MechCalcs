import type { SupabaseClient } from "@supabase/supabase-js";
import { authenticateSupabaseRequest } from "../_shared/auth.ts";
import {
  CORS_HEADERS,
  EngiCalcHttpError,
  errorResponse,
  jsonResponse,
} from "../_shared/errors.ts";
import { fromCanonicalSi } from "../_shared/units.ts";

export const VALID_TABLE_SLUGS = [
  "fluid_densities",
  "asme_pipe_schedules",
  "saturated_steam_pt",
  "refrigerant_pt",
  "belt_bearing_tolerances",
  "material_yield_strengths",
  "fastener_torques",
  "duct_friction",
] as const;

export type ValidTableSlug = (typeof VALID_TABLE_SLUGS)[number];

export interface DatasetMetadataRow {
  slug: string;
  display_name: string;
  category_number: number;
  linked_module: string | null;
  source_standard: string;
  version: number;
  supports_interpolation: boolean;
  min_temp_c: number | null;
  max_temp_c: number | null;
  min_pressure_kpa: number | null;
  max_pressure_kpa: number | null;
  updated_at: string;
}

export interface TableDetailPayload {
  metadata: DatasetMetadataRow;
  rows: Record<string, unknown>[];
}

export interface TableRepository {
  listManifest(): Promise<DatasetMetadataRow[]>;
  getTableBySlug(slug: ValidTableSlug): Promise<TableDetailPayload | null>;
}

export interface TablesHandlerDeps {
  authenticate: (
    req: Request,
  ) => Promise<{ userId: string; repo: TableRepository } | null>;
}

const ORDER_BY_MAP: Record<
  ValidTableSlug,
  { column: string; ascending: boolean }
> = {
  fluid_densities: { column: "fluid_name", ascending: true },
  asme_pipe_schedules: { column: "nps_inches", ascending: true },
  saturated_steam_pt: { column: "temp_c", ascending: true },
  refrigerant_pt: { column: "temp_c", ascending: true },
  belt_bearing_tolerances: { column: "designation", ascending: true },
  material_yield_strengths: { column: "material_name", ascending: true },
  fastener_torques: { column: "dry_torque_nm", ascending: true },
  duct_friction: { column: "equivalent_diameter_mm", ascending: true },
};

export function createSupabaseTableRepository(
  supabase: SupabaseClient,
): TableRepository {
  return {
    async listManifest() {
      const { data, error } = await supabase
        .from("dataset_metadata")
        .select("*")
        .order("category_number", { ascending: true })
        .order("slug", { ascending: true });
      if (error) {
        throw new EngiCalcHttpError(500, "INVALID_PAYLOAD", error.message);
      }
      return (data ?? []) as DatasetMetadataRow[];
    },

    async getTableBySlug(slug: ValidTableSlug) {
      const { data: metadata, error: metaErr } = await supabase
        .from("dataset_metadata")
        .select("*")
        .eq("slug", slug)
        .maybeSingle();
      if (metaErr) {
        throw new EngiCalcHttpError(500, "INVALID_PAYLOAD", metaErr.message);
      }
      if (!metadata) {
        return null;
      }

      const orderSpec = ORDER_BY_MAP[slug];
      const { data: rows, error: rowsErr } = await supabase
        .from(slug)
        .select("*")
        .order(orderSpec.column, { ascending: orderSpec.ascending });
      if (rowsErr) {
        throw new EngiCalcHttpError(500, "INVALID_PAYLOAD", rowsErr.message);
      }

      return {
        metadata: metadata as DatasetMetadataRow,
        rows: (rows ?? []) as Record<string, unknown>[],
      };
    },
  };
}

export const defaultTablesAuth: TablesHandlerDeps["authenticate"] = async (
  req: Request,
) => {
  const ctx = await authenticateSupabaseRequest(req);
  if (!ctx) return null;
  return {
    userId: ctx.userId,
    repo: createSupabaseTableRepository(ctx.supabase),
  };
};

function convertRowToImperial(
  slug: ValidTableSlug,
  row: Record<string, unknown>,
): Record<string, unknown> {
  const num = (key: string): number | null => {
    const val = row[key];
    return typeof val === "number" && Number.isFinite(val) ? val : null;
  };

  switch (slug) {
    case "fluid_densities": {
      const density = num("density_kg_m3");
      return {
        ...row,
        density_lb_ft3: density !== null
          ? fromCanonicalSi("density", density, "lb/ft^3")
          : null,
      };
    }
    case "asme_pipe_schedules": {
      const od = num("outer_diameter_mm");
      const wt = num("wall_thickness_mm");
      const id = num("inner_diameter_mm");
      const area = num("internal_area_m2");
      return {
        ...row,
        outer_diameter_in: od !== null
          ? fromCanonicalSi("length", od * 0.001, "in")
          : null,
        wall_thickness_in: wt !== null
          ? fromCanonicalSi("length", wt * 0.001, "in")
          : null,
        inner_diameter_in: id !== null
          ? fromCanonicalSi("length", id * 0.001, "in")
          : null,
        internal_area_ft2: area !== null
          ? fromCanonicalSi("area", area, "ft^2")
          : null,
      };
    }
    case "saturated_steam_pt":
    case "refrigerant_pt": {
      const tempC = num("temp_c");
      const pressKpa = num("pressure_kpa");
      return {
        ...row,
        temp_f: tempC !== null
          ? fromCanonicalSi("temperature", tempC + 273.15, "F")
          : null,
        pressure_psi: pressKpa !== null
          ? fromCanonicalSi("pressure", pressKpa * 1000, "psi")
          : null,
      };
    }
    case "belt_bearing_tolerances": {
      const minMm = num("tolerance_min_mm");
      const maxMm = num("tolerance_max_mm");
      return {
        ...row,
        tolerance_min_in: minMm !== null
          ? fromCanonicalSi("length", minMm * 0.001, "in")
          : null,
        tolerance_max_in: maxMm !== null
          ? fromCanonicalSi("length", maxMm * 0.001, "in")
          : null,
      };
    }
    case "material_yield_strengths": {
      const ys = num("yield_strength_mpa");
      const uts = num("ultimate_tensile_mpa");
      const mod = num("elastic_modulus_gpa");
      return {
        ...row,
        yield_strength_ksi: ys !== null
          ? fromCanonicalSi("stress", ys * 1e6, "ksi")
          : null,
        ultimate_tensile_ksi: uts !== null
          ? fromCanonicalSi("stress", uts * 1e6, "ksi")
          : null,
        elastic_modulus_ksi: mod !== null
          ? fromCanonicalSi("stress", mod * 1e9, "ksi")
          : null,
      };
    }
    case "fastener_torques": {
      const dry = num("dry_torque_nm");
      const lub = num("lubricated_torque_nm");
      const proof = num("proof_load_kn");
      return {
        ...row,
        dry_torque_lb_ft: dry !== null
          ? fromCanonicalSi("torque", dry, "lb·ft")
          : null,
        lubricated_torque_lb_ft: lub !== null
          ? fromCanonicalSi("torque", lub, "lb·ft")
          : null,
        proof_load_lbf: proof !== null
          ? fromCanonicalSi("force", proof * 1000, "lbf")
          : null,
      };
    }
    case "duct_friction": {
      const dia = num("equivalent_diameter_mm");
      const flow = num("airflow_l_s");
      const vel = num("velocity_m_s");
      return {
        ...row,
        equivalent_diameter_in: dia !== null
          ? fromCanonicalSi("length", dia * 0.001, "in")
          : null,
        airflow_cfm: flow !== null
          ? fromCanonicalSi("volumetric_flow", flow * 0.001, "CFM")
          : null,
        velocity_ft_s: vel !== null
          ? fromCanonicalSi("velocity", vel, "ft/s")
          : null,
      };
    }
  }
}

function extractTablesSubpath(pathname: string): string {
  const cleaned = pathname.replace(/\/+$/, "");
  const patterns = [
    /^\/functions\/v1\/tables\/?(.*)$/,
    /^\/v1\/tables\/?(.*)$/,
    /^\/tables\/?(.*)$/,
  ];
  for (const re of patterns) {
    const match = cleaned.match(re);
    if (match) return match[1] ?? "";
  }
  return cleaned.replace(/^\/+/, "");
}

export function createTablesHandler(deps: TablesHandlerDeps) {
  return async (req: Request): Promise<Response> => {
    if (req.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (req.method !== "GET") {
      return errorResponse(
        new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "Only GET is supported on /v1/tables.",
        ),
      );
    }

    try {
      const auth = await deps.authenticate(req);
      if (!auth) {
        return errorResponse(
          new EngiCalcHttpError(
            401,
            "UNAUTHORIZED",
            "Missing or invalid Supabase JWT.",
          ),
        );
      }

      const url = new URL(req.url);
      const subpath = extractTablesSubpath(url.pathname);
      if (!subpath) {
        return errorResponse(
          new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            "Specify /v1/tables/manifest or /v1/tables/:slug.",
          ),
        );
      }

      if (subpath === "manifest") {
        const manifest = await auth.repo.listManifest();
        return jsonResponse(manifest, 200);
      }

      if (!VALID_TABLE_SLUGS.includes(subpath as ValidTableSlug)) {
        return errorResponse(
          new EngiCalcHttpError(
            404,
            "REFERENCE_RECORD_NOT_FOUND",
            `Unknown reference table slug '${subpath}'.`,
          ),
        );
      }

      const slug = subpath as ValidTableSlug;
      const unitSystem = (url.searchParams.get("unit_system") ?? "si")
        .toLowerCase();
      if (unitSystem !== "si" && unitSystem !== "imperial") {
        return errorResponse(
          new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            `Unsupported unit_system '${unitSystem}'. Expected 'si' or 'imperial'.`,
          ),
        );
      }

      const detail = await auth.repo.getTableBySlug(slug);
      if (!detail) {
        return errorResponse(
          new EngiCalcHttpError(
            404,
            "REFERENCE_RECORD_NOT_FOUND",
            `Reference dataset '${slug}' was not found.`,
          ),
        );
      }

      const rows = unitSystem === "imperial"
        ? detail.rows.map((r) => convertRowToImperial(slug, r))
        : detail.rows;

      return jsonResponse({ metadata: detail.metadata, rows }, 200);
    } catch (err) {
      if (err instanceof EngiCalcHttpError) {
        return errorResponse(err);
      }
      const message = err instanceof Error
        ? err.message
        : "Unexpected server error.";
      return errorResponse(
        new EngiCalcHttpError(500, "INVALID_PAYLOAD", message),
      );
    }
  };
}
