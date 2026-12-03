import { EngiCalcHttpError } from "../_shared/errors.ts";
import {
  fromCanonicalSi,
  getAlternateDisplayUnit,
  getCanonicalSiUnit,
  isSupportedUnit,
  toCanonicalSi,
  UnitConversionError,
  type UnitDimension,
} from "../_shared/units.ts";

export const STANDARD_GRAVITY_M_S2 = 9.80665;

export interface FluidDensityRecord {
  id: string;
  fluid_name: string;
  condition_label: string;
  density_kg_m3: number;
  specific_gravity: number;
  source_standard: string;
}

export interface ReferenceLookup {
  fetchFluidDensityById(recordId: string): Promise<FluidDensityRecord | null>;
}

export interface SolveInputParam {
  value: number;
  unit: string;
}

export interface InjectedReferenceInput {
  table_slug: string;
  record_id: string;
  parameter_key: string;
}

export interface PressureHeadRequest {
  module: "pressure_head";
  sub_formula: "unit_scale" | "static_head";
  target_variable: string;
  output_unit: string;
  inputs: Record<string, SolveInputParam>;
  injected_reference?: InjectedReferenceInput | null;
}

export interface SolveSuccessResponse {
  status: "ok";
  module: "pressure_head";
  sub_formula: "unit_scale" | "static_head";
  result: {
    variable: string;
    value: number;
    unit: string;
    canonical_si: { value: number; unit: string };
    alternate_display: { value: number; unit: string };
  };
  audit_trace: {
    governing_equation: string;
    normalized_si_inputs: Record<string, { value: number; unit: string }>;
    injected_reference?: {
      table_slug: string;
      record_id: string;
      label: string;
      source_standard: string;
    };
  };
}

const TARGET_DIMENSION: Record<string, UnitDimension> = {
  P: "pressure",
  rho: "density",
  h: "length",
};

function convertToSiOrThrow(
  dimension: UnitDimension,
  value: number,
  unit: string,
): number {
  try {
    return toCanonicalSi(dimension, value, unit);
  } catch (err) {
    if (err instanceof UnitConversionError) {
      throw new EngiCalcHttpError(400, "INVALID_PAYLOAD", err.message);
    }
    throw err;
  }
}

function convertFromSiOrThrow(
  dimension: UnitDimension,
  siValue: number,
  unit: string,
): number {
  try {
    return fromCanonicalSi(dimension, siValue, unit);
  } catch (err) {
    if (err instanceof UnitConversionError) {
      throw new EngiCalcHttpError(400, "INVALID_PAYLOAD", err.message);
    }
    throw err;
  }
}

export async function solvePressureHead(
  req: PressureHeadRequest,
  lookup: ReferenceLookup,
): Promise<SolveSuccessResponse> {
  if (req.sub_formula === "unit_scale") {
    if (req.target_variable !== "P") {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        "unit_scale only supports target_variable 'P'.",
      );
    }
    if (req.injected_reference) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        "unit_scale does not accept injected_reference.",
      );
    }
    const inputP = req.inputs["P"];
    if (!inputP || Object.keys(req.inputs).length !== 1) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        "unit_scale requires exactly inputs.P.",
      );
    }
    if (!isSupportedUnit("pressure", req.output_unit)) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        `Unsupported output_unit '${req.output_unit}' for pressure.`,
      );
    }

    const pSi = convertToSiOrThrow("pressure", inputP.value, inputP.unit);
    const pOut = convertFromSiOrThrow("pressure", pSi, req.output_unit);
    const altUnit = getAlternateDisplayUnit("pressure", req.output_unit);
    const pAlt = convertFromSiOrThrow("pressure", pSi, altUnit);

    return {
      status: "ok",
      module: "pressure_head",
      sub_formula: "unit_scale",
      result: {
        variable: "P",
        value: pOut,
        unit: req.output_unit,
        canonical_si: { value: pSi, unit: getCanonicalSiUnit("pressure") },
        alternate_display: { value: pAlt, unit: altUnit },
      },
      audit_trace: {
        governing_equation: "P_out = P_in",
        normalized_si_inputs: {
          P: { value: pSi, unit: "Pa" },
        },
      },
    };
  }

  // sub_formula === "static_head": P = rho * g * h
  if (!["P", "rho", "h"].includes(req.target_variable)) {
    throw new EngiCalcHttpError(
      400,
      "INVALID_PAYLOAD",
      `Unsupported target_variable '${req.target_variable}' for static_head. Expected P, rho, or h.`,
    );
  }

  const targetDim = TARGET_DIMENSION[req.target_variable];
  if (!isSupportedUnit(targetDim, req.output_unit)) {
    throw new EngiCalcHttpError(
      400,
      "INVALID_PAYLOAD",
      `Unsupported output_unit '${req.output_unit}' for ${req.target_variable}.`,
    );
  }

  if (req.inputs[req.target_variable] !== undefined) {
    throw new EngiCalcHttpError(
      400,
      "INVALID_PAYLOAD",
      `Target variable '${req.target_variable}' must not be supplied in inputs.`,
    );
  }

  let injectedTrace: SolveSuccessResponse["audit_trace"]["injected_reference"];
  let rhoSi: number | undefined;
  let pSi: number | undefined;
  let hSi: number | undefined;

  if (req.target_variable === "rho") {
    if (req.injected_reference) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        "Cannot supply injected_reference for fluid_densities when target_variable is 'rho'.",
      );
    }
    const pIn = req.inputs["P"];
    const hIn = req.inputs["h"];
    if (!pIn || !hIn || Object.keys(req.inputs).length !== 2) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        "Solving for 'rho' requires inputs.P and inputs.h.",
      );
    }
    pSi = convertToSiOrThrow("pressure", pIn.value, pIn.unit);
    hSi = convertToSiOrThrow("length", hIn.value, hIn.unit);
    if (pSi <= 0 || hSi <= 0) {
      throw new EngiCalcHttpError(
        422,
        "PHYSICAL_CONSTRAINT_VIOLATION",
        "Static head solving for density requires P > 0 and h > 0.",
      );
    }
    rhoSi = pSi / (STANDARD_GRAVITY_M_S2 * hSi);
  } else {
    // Target is "P" or "h": rho comes either from inputs.rho OR injected_reference
    const manualRho = req.inputs["rho"];
    const hasRef = Boolean(req.injected_reference);
    if ((manualRho && hasRef) || (!manualRho && !hasRef)) {
      throw new EngiCalcHttpError(
        400,
        "INVALID_PAYLOAD",
        "Provide fluid density either via inputs.rho OR via injected_reference (not both, not neither).",
      );
    }

    if (manualRho) {
      rhoSi = convertToSiOrThrow("density", manualRho.value, manualRho.unit);
    } else if (req.injected_reference) {
      const ref = req.injected_reference;
      if (
        ref.table_slug !== "fluid_densities" ||
        ref.parameter_key !== "density_kg_m3"
      ) {
        throw new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "static_head only accepts injected_reference from table_slug 'fluid_densities' with parameter_key 'density_kg_m3'.",
        );
      }
      const record = await lookup.fetchFluidDensityById(ref.record_id);
      if (!record) {
        throw new EngiCalcHttpError(
          404,
          "REFERENCE_RECORD_NOT_FOUND",
          `fluid_densities record '${ref.record_id}' was not found.`,
        );
      }
      rhoSi = record.density_kg_m3;
      injectedTrace = {
        table_slug: "fluid_densities",
        record_id: record.id,
        label:
          `${record.fluid_name} (${record.condition_label}: ${record.density_kg_m3} kg/m³)`,
        source_standard: record.source_standard,
      };
    }

    if (rhoSi === undefined || rhoSi <= 0) {
      throw new EngiCalcHttpError(
        422,
        "PHYSICAL_CONSTRAINT_VIOLATION",
        "Fluid density (rho) must be strictly positive (> 0).",
      );
    }

    if (req.target_variable === "P") {
      const hIn = req.inputs["h"];
      const expectedKeys = manualRho ? 2 : 1;
      if (!hIn || Object.keys(req.inputs).length !== expectedKeys) {
        throw new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "Solving for 'P' requires h and rho (via input or injected_reference).",
        );
      }
      hSi = convertToSiOrThrow("length", hIn.value, hIn.unit);
      if (hSi <= 0) {
        throw new EngiCalcHttpError(
          422,
          "PHYSICAL_CONSTRAINT_VIOLATION",
          "Hydraulic head (h) must be strictly positive (> 0).",
        );
      }
      pSi = rhoSi * STANDARD_GRAVITY_M_S2 * hSi;
    } else {
      // target_variable === "h"
      const pIn = req.inputs["P"];
      const expectedKeys = manualRho ? 2 : 1;
      if (!pIn || Object.keys(req.inputs).length !== expectedKeys) {
        throw new EngiCalcHttpError(
          400,
          "INVALID_PAYLOAD",
          "Solving for 'h' requires P and rho (via input or injected_reference).",
        );
      }
      pSi = convertToSiOrThrow("pressure", pIn.value, pIn.unit);
      if (pSi <= 0) {
        throw new EngiCalcHttpError(
          422,
          "PHYSICAL_CONSTRAINT_VIOLATION",
          "Pressure (P) must be strictly positive (> 0) for static head.",
        );
      }
      hSi = pSi / (rhoSi * STANDARD_GRAVITY_M_S2);
    }
  }

  const targetSiValue = req.target_variable === "P"
    ? pSi!
    : req.target_variable === "h"
    ? hSi!
    : rhoSi!;
  const outValue = convertFromSiOrThrow(
    targetDim,
    targetSiValue,
    req.output_unit,
  );
  const altUnit = getAlternateDisplayUnit(targetDim, req.output_unit);
  const altValue = convertFromSiOrThrow(targetDim, targetSiValue, altUnit);

  const normalizedInputs: Record<string, { value: number; unit: string }> = {
    g: { value: STANDARD_GRAVITY_M_S2, unit: "m/s^2" },
  };
  if (req.target_variable !== "rho") {
    normalizedInputs.rho = { value: rhoSi!, unit: "kg/m^3" };
  }
  if (req.target_variable !== "h") {
    normalizedInputs.h = { value: hSi!, unit: "m" };
  }
  if (req.target_variable !== "P") {
    normalizedInputs.P = { value: pSi!, unit: "Pa" };
  }

  const governingEq = req.target_variable === "P"
    ? "P = rho * g * h"
    : req.target_variable === "h"
    ? "h = P / (rho * g)"
    : "rho = P / (g * h)";

  return {
    status: "ok",
    module: "pressure_head",
    sub_formula: "static_head",
    result: {
      variable: req.target_variable,
      value: outValue,
      unit: req.output_unit,
      canonical_si: {
        value: targetSiValue,
        unit: getCanonicalSiUnit(targetDim),
      },
      alternate_display: {
        value: altValue,
        unit: altUnit,
      },
    },
    audit_trace: {
      governing_equation: governingEq,
      normalized_si_inputs: normalizedInputs,
      ...(injectedTrace ? { injected_reference: injectedTrace } : {}),
    },
  };
}
