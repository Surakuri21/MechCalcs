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
  type FluidDensityRecord,
  type ReferenceLookup,
  solvePressureHead,
} from "./pressure_head.ts";

export type { FluidDensityRecord, ReferenceLookup };

const InputParamSchema = z.object({
  value: z.number().finite(),
  unit: z.string().min(1),
});

const InjectedReferenceSchema = z.object({
  table_slug: z.string().min(1),
  record_id: z.string().uuid(),
  parameter_key: z.string().min(1),
});

const SolveRequestSchema = z.object({
  module: z.string().min(1),
  sub_formula: z.string().min(1),
  target_variable: z.string().min(1),
  output_unit: z.string().min(1),
  inputs: z.record(z.string(), InputParamSchema),
  injected_reference: InjectedReferenceSchema.nullable().optional(),
});

export interface SolveHandlerDeps {
  authenticate: (
    req: Request,
  ) => Promise<{ userId: string; lookup: ReferenceLookup } | null>;
}

export function createSupabaseReferenceLookup(
  supabase: SupabaseClient,
): ReferenceLookup {
  return {
    async fetchFluidDensityById(
      recordId: string,
    ): Promise<FluidDensityRecord | null> {
      const { data, error } = await supabase
        .from("fluid_densities")
        .select("*")
        .eq("id", recordId)
        .maybeSingle();
      if (error) {
        throw new EngiCalcHttpError(500, "INVALID_PAYLOAD", error.message);
      }
      return (data as FluidDensityRecord | null) ?? null;
    },
  };
}

export const defaultSolveAuth: SolveHandlerDeps["authenticate"] = async (
  req: Request,
) => {
  const ctx = await authenticateSupabaseRequest(req);
  if (!ctx) return null;
  return {
    userId: ctx.userId,
    lookup: createSupabaseReferenceLookup(ctx.supabase),
  };
};

export function createSolveHandler(deps: SolveHandlerDeps) {
  return async (req: Request): Promise<Response> => {
    if (req.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (req.method !== "POST") {
      return errorResponse(
        new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "Only POST is supported on /v1/solve.",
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

      let rawBody: unknown;
      try {
        rawBody = await req.json();
      } catch {
        return errorResponse(
          new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            "Malformed JSON request body.",
          ),
        );
      }

      const parsed = SolveRequestSchema.safeParse(rawBody);
      if (!parsed.success) {
        return errorResponse(
          new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            parsed.error.issues.map((i) => `${i.path.join(".")}: ${i.message}`)
              .join("; "),
          ),
        );
      }

      const body = parsed.data;
      if (body.module !== "pressure_head") {
        return errorResponse(
          new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            `Module '${body.module}' is not yet enabled in Phase 2 (only 'pressure_head' is active).`,
          ),
        );
      }

      if (
        body.sub_formula !== "unit_scale" && body.sub_formula !== "static_head"
      ) {
        return errorResponse(
          new EngiCalcHttpError(
            400,
            "INVALID_PAYLOAD",
            `Unknown sub_formula '${body.sub_formula}' for pressure_head.`,
          ),
        );
      }

      const result = await solvePressureHead(
        {
          module: "pressure_head",
          sub_formula: body.sub_formula,
          target_variable: body.target_variable,
          output_unit: body.output_unit,
          inputs: body.inputs,
          injected_reference: body.injected_reference,
        },
        auth.lookup,
      );

      return jsonResponse(result, 200);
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
