import type { SupabaseClient } from "@supabase/supabase-js";
import { z } from "zod";
import { authenticateSupabaseRequest } from "../_shared/auth.ts";
import {
  CORS_HEADERS,
  EngiCalcHttpError,
  errorResponse,
  jsonResponse,
} from "../_shared/errors.ts";
import {
  fromCanonicalSi,
  isSupportedUnit,
  toCanonicalSi,
  UnitConversionError,
} from "../_shared/units.ts";
import { VALID_TABLE_SLUGS, type ValidTableSlug } from "../tables/handler.ts";

/**
 * Tables exposed through POST /v1/interpolate. Both are curated 1D P–T curves
 * flagged `supports_interpolation = true` in dataset_metadata.
 */
export const INTERPOLATABLE_SLUGS = [
  "saturated_steam_pt",
  "refrigerant_pt",
] as const;
export type InterpolatableSlug = (typeof INTERPOLATABLE_SLUGS)[number];

export type InterpolationAxis = "temp_c" | "pressure_kpa";

export interface InterpolationAxisRow {
  temp_c: number;
  pressure_kpa: number;
}

export interface InterpolationMetadata {
  slug: string;
  source_standard: string;
  supports_interpolation: boolean;
  min_temp_c: number | null;
  max_temp_c: number | null;
  min_pressure_kpa: number | null;
  max_pressure_kpa: number | null;
}

export interface InterpolateRepository {
  getMetadata(slug: string): Promise<InterpolationMetadata | null>;
  getRows(
    slug: InterpolatableSlug,
    refrigerantCode: string | null,
  ): Promise<InterpolationAxisRow[]>;
}

export interface InterpolateHandlerDeps {
  authenticate: (
    req: Request,
  ) => Promise<{ userId: string; repo: InterpolateRepository } | null>;
}

const InterpolateRequestSchema = z.object({
  table_slug: z.string().min(1),
  refrigerant_code: z.string().min(1).nullable().optional(),
  known_axis: z.enum(["temp_c", "pressure_kpa"]),
  input_value: z.number().finite(),
  input_unit: z.string().min(1),
  output_unit: z.string().min(1),
});

type InterpolateRequest = z.infer<typeof InterpolateRequestSchema>;

export function isInterpolatableSlug(slug: string): slug is InterpolatableSlug {
  return (INTERPOLATABLE_SLUGS as readonly string[]).includes(slug);
}

export function createSupabaseInterpolateRepository(
  supabase: SupabaseClient,
): InterpolateRepository {
  return {
    async getMetadata(slug: string): Promise<InterpolationMetadata | null> {
      const { data, error } = await supabase
        .from("dataset_metadata")
        .select(
          "slug, source_standard, supports_interpolation, min_temp_c, max_temp_c, min_pressure_kpa, max_pressure_kpa",
        )
        .eq("slug", slug)
        .maybeSingle();
      if (error) {
        throw new EngiCalcHttpError(500, "INVALID_PAYLOAD", error.message);
      }
      return (data as InterpolationMetadata | null) ?? null;
    },

    async getRows(
      slug: InterpolatableSlug,
      refrigerantCode: string | null,
    ): Promise<InterpolationAxisRow[]> {
      let query = supabase
        .from(slug)
        .select("temp_c, pressure_kpa")
        .order("temp_c", { ascending: true });

      if (slug === "refrigerant_pt") {
        if (!refrigerantCode) {
          throw new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            "refrigerant_pt requires a refrigerant_code (for example R-134a or R-410A).",
          );
        }
        query = query.eq("refrigerant_code", refrigerantCode);
      }

      const { data, error } = await query;
      if (error) {
        throw new EngiCalcHttpError(500, "INVALID_PAYLOAD", error.message);
      }
      return (data ?? []) as InterpolationAxisRow[];
    },
  };
}

export const defaultInterpolateAuth: InterpolateHandlerDeps["authenticate"] =
  async (
    req: Request,
  ) => {
    const ctx = await authenticateSupabaseRequest(req);
    if (!ctx) return null;
    return {
      userId: ctx.userId,
      repo: createSupabaseInterpolateRepository(ctx.supabase),
    };
  };

function roundTo(value: number, decimals = 6): number {
  const factor = 10 ** decimals;
  return Math.round(value * factor) / factor;
}

/** Normalize a raw input into the table's canonical axis units (°C or kPa). */
function toCanonicalAxisValue(
  axis: InterpolationAxis,
  value: number,
  unit: string,
): number {
  if (axis === "temp_c") {
    if (!isSupportedUnit("temperature", unit)) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        `Unsupported temperature unit '${unit}'. Allowed: K, C, F, R.`,
      );
    }
    return toCanonicalSi("temperature", value, unit) - 273.15;
  }
  if (!isSupportedUnit("pressure", unit)) {
    throw new EngiCalcHttpError(
      400,
      "INVALID_PAYLOAD",
      `Unsupported pressure unit '${unit}'.`,
    );
  }
  return toCanonicalSi("pressure", value, unit) / 1000.0;
}

function assertWithinCuratedBounds(
  axis: InterpolationAxis,
  canonicalValue: number,
  metadata: InterpolationMetadata,
): void {
  const min = axis === "temp_c"
    ? metadata.min_temp_c
    : metadata.min_pressure_kpa;
  const max = axis === "temp_c"
    ? metadata.max_temp_c
    : metadata.max_pressure_kpa;
  if (min === null || max === null) return;
  if (canonicalValue < min || canonicalValue > max) {
    const unit = axis === "temp_c" ? "C" : "kPa";
    const axisLabel = axis === "temp_c" ? "temperature" : "pressure";
    throw new EngiCalcHttpError(
      422,
      "OUT_OF_TABLE_BOUNDS",
      `Input ${axisLabel} ${
        roundTo(canonicalValue)
      } ${unit} exceeds curated ${metadata.slug} bounds [${min} ${unit}, ${max} ${unit}]. Extrapolation is disabled.`,
      { min, max, unit },
    );
  }
}

type Bracket =
  | { kind: "exact"; index: number }
  | { kind: "between"; lower: number; upper: number }
  | { kind: "outside" };

function locateBracket(
  rows: InterpolationAxisRow[],
  axis: InterpolationAxis,
  value: number,
): Bracket {
  for (let i = 0; i < rows.length; i += 1) {
    if (Math.abs(rows[i][axis] - value) <= 1e-9) {
      return { kind: "exact", index: i };
    }
  }
  for (let i = 0; i < rows.length - 1; i += 1) {
    const lower = rows[i][axis];
    const upper = rows[i + 1][axis];
    if (value > lower && value < upper) {
      return { kind: "between", lower: i, upper: i + 1 };
    }
  }
  return { kind: "outside" };
}

function buildResult(
  targetAxis: InterpolationAxis,
  canonicalValue: number,
  outputUnit: string,
) {
  if (targetAxis === "pressure_kpa") {
    if (!isSupportedUnit("pressure", outputUnit)) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        `Unsupported output pressure unit '${outputUnit}'.`,
      );
    }
    const siValue = canonicalValue * 1000.0;
    return {
      target_axis: "pressure_kpa",
      value: roundTo(fromCanonicalSi("pressure", siValue, outputUnit)),
      unit: outputUnit,
      canonical_si: { value: roundTo(siValue, 4), unit: "Pa" },
    };
  }

  if (!isSupportedUnit("temperature", outputUnit)) {
    throw new EngiCalcHttpError(
      400,
      "INVALID_PAYLOAD",
      `Unsupported output temperature unit '${outputUnit}'. Allowed: K, C, F, R.`,
    );
  }
  const kelvin = canonicalValue + 273.15;
  return {
    target_axis: "temp_c",
    value: roundTo(fromCanonicalSi("temperature", kelvin, outputUnit)),
    unit: outputUnit,
    canonical_si: { value: roundTo(kelvin, 6), unit: "K" },
  };
}

function classifySlug(slug: string): void {
  if (isInterpolatableSlug(slug)) return;
  if (
    (VALID_TABLE_SLUGS as readonly string[]).includes(slug as ValidTableSlug)
  ) {
    throw new EngiCalcHttpError(
      400,
      "INVALID_PAYLOAD",
      `Table '${slug}' does not support interpolation. Use /v1/tables/:slug for direct lookups.`,
    );
  }
  throw new EngiCalcHttpError(
    404,
    "REFERENCE_RECORD_NOT_FOUND",
    `Unknown reference table slug '${slug}'.`,
  );
}

export function createInterpolateHandler(deps: InterpolateHandlerDeps) {
  return async (req: Request): Promise<Response> => {
    if (req.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (req.method !== "POST") {
      return errorResponse(
        new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "Only POST is supported on /v1/interpolate.",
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

      let raw: unknown;
      try {
        raw = await req.json();
      } catch {
        throw new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "Request body must be valid JSON.",
        );
      }

      const parsed = InterpolateRequestSchema.safeParse(raw);
      if (!parsed.success) {
        throw new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          `Invalid interpolate payload: ${
            parsed.error.issues.map((i) => i.message).join("; ")
          }`,
        );
      }
      const request: InterpolateRequest = parsed.data;

      classifySlug(request.table_slug);

      if (isInterpolatableSlug(request.table_slug)) {
        if (
          request.table_slug === "refrigerant_pt" && !request.refrigerant_code
        ) {
          throw new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            "refrigerant_pt requires a refrigerant_code (for example R-134a or R-410A).",
          );
        }
      }

      const metadata = await auth.repo.getMetadata(request.table_slug);
      if (!metadata) {
        throw new EngiCalcHttpError(
          404,
          "REFERENCE_RECORD_NOT_FOUND",
          `Reference dataset '${request.table_slug}' was not found.`,
        );
      }
      if (!metadata.supports_interpolation) {
        throw new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          `Table '${request.table_slug}' is not flagged for interpolation.`,
        );
      }

      const slug = request.table_slug as InterpolatableSlug;
      const tableRows = await auth.repo.getRows(
        slug,
        request.refrigerant_code ?? null,
      );
      if (tableRows.length === 0) {
        throw new EngiCalcHttpError(
          404,
          "REFERENCE_RECORD_NOT_FOUND",
          `No curated rows found for '${slug}'.`,
        );
      }

      const rows = [...tableRows].sort(
        (a, b) => a[request.known_axis] - b[request.known_axis],
      );

      const canonicalInput = toCanonicalAxisValue(
        request.known_axis,
        request.input_value,
        request.input_unit,
      );

      assertWithinCuratedBounds(request.known_axis, canonicalInput, metadata);

      const bracket = locateBracket(rows, request.known_axis, canonicalInput);
      const targetAxis: InterpolationAxis = request.known_axis === "temp_c"
        ? "pressure_kpa"
        : "temp_c";

      let lowerRow: InterpolationAxisRow;
      let upperRow: InterpolationAxisRow;
      let targetValue: number;
      let isExact: boolean;

      if (bracket.kind === "exact") {
        lowerRow = rows[bracket.index];
        upperRow = rows[bracket.index];
        targetValue = lowerRow[targetAxis];
        isExact = true;
      } else if (bracket.kind === "between") {
        lowerRow = rows[bracket.lower];
        upperRow = rows[bracket.upper];
        const span = upperRow[request.known_axis] -
          lowerRow[request.known_axis];
        const ratio = (canonicalInput - lowerRow[request.known_axis]) / span;
        targetValue = lowerRow[targetAxis] +
          (upperRow[targetAxis] - lowerRow[targetAxis]) * ratio;
        isExact = false;
      } else {
        const axisValues = rows.map((r) => r[request.known_axis]);
        const rowMin = Math.min(...axisValues);
        const rowMax = Math.max(...axisValues);
        const unit = request.known_axis === "temp_c" ? "C" : "kPa";
        throw new EngiCalcHttpError(
          422,
          "OUT_OF_TABLE_BOUNDS",
          `Input ${
            roundTo(canonicalInput)
          } ${unit} falls outside the curated rows for '${slug}' [${
            roundTo(rowMin)
          }, ${roundTo(rowMax)}]. Extrapolation is disabled.`,
          { min: rowMin, max: rowMax, unit },
        );
      }

      const result = buildResult(targetAxis, targetValue, request.output_unit);

      return jsonResponse({
        status: "ok",
        table_slug: slug,
        interpolation_method: "BOUNDED_1D_LINEAR",
        is_exact_table_hit: isExact,
        result,
        bounding_rows: {
          lower: {
            temp_c: lowerRow.temp_c,
            pressure_kpa: lowerRow.pressure_kpa,
          },
          upper: {
            temp_c: upperRow.temp_c,
            pressure_kpa: upperRow.pressure_kpa,
          },
        },
        bounds_metadata: {
          min_temp_c: metadata.min_temp_c,
          max_temp_c: metadata.max_temp_c,
          min_pressure_kpa: metadata.min_pressure_kpa,
          max_pressure_kpa: metadata.max_pressure_kpa,
          source_standard: metadata.source_standard,
        },
      }, 200);
    } catch (err) {
      if (err instanceof EngiCalcHttpError) {
        return errorResponse(err);
      }
      if (err instanceof UnitConversionError) {
        return errorResponse(
          new EngiCalcHttpError(400, "INVALID_PAYLOAD", err.message),
        );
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
