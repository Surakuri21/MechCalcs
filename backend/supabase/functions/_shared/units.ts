export type UnitDimension =
  | "pressure"
  | "stress"
  | "length"
  | "area"
  | "density"
  | "volumetric_flow"
  | "velocity"
  | "power"
  | "torque"
  | "angular_speed"
  | "temperature"
  | "force"
  | "mass";

export class UnitConversionError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "UnitConversionError";
  }
}

interface LinearFactorTable {
  canonicalUnit: string;
  factorsToSi: Record<string, number>;
  siUnits: ReadonlySet<string>;
  defaultSiAlt: string;
  defaultImperialAlt: string;
}

const LINEAR_DIMENSIONS: Record<
  Exclude<UnitDimension, "temperature">,
  LinearFactorTable
> = {
  pressure: {
    canonicalUnit: "Pa",
    factorsToSi: {
      Pa: 1.0,
      kPa: 1_000.0,
      MPa: 1_000_000.0,
      bar: 100_000.0,
      psi: 6_894.757293168,
      atm: 101_325.0,
      mmHg: 133.322387415,
      inH2O: 249.08891,
    },
    siUnits: new Set(["Pa", "kPa", "MPa", "bar", "atm", "mmHg"]),
    defaultSiAlt: "kPa",
    defaultImperialAlt: "psi",
  },
  stress: {
    canonicalUnit: "Pa",
    factorsToSi: {
      Pa: 1.0,
      kPa: 1_000.0,
      MPa: 1_000_000.0,
      GPa: 1_000_000_000.0,
      psi: 6_894.757293168,
      ksi: 6_894_757.293168,
    },
    siUnits: new Set(["Pa", "kPa", "MPa", "GPa"]),
    defaultSiAlt: "MPa",
    defaultImperialAlt: "ksi",
  },
  length: {
    canonicalUnit: "m",
    factorsToSi: {
      m: 1.0,
      mm: 0.001,
      cm: 0.01,
      km: 1_000.0,
      ft: 0.3048,
      in: 0.0254,
    },
    siUnits: new Set(["m", "mm", "cm", "km"]),
    defaultSiAlt: "m",
    defaultImperialAlt: "ft",
  },
  area: {
    canonicalUnit: "m^2",
    factorsToSi: {
      "m^2": 1.0,
      "cm^2": 1e-4,
      "mm^2": 1e-6,
      "ft^2": 0.09290304,
      "in^2": 0.00064516,
    },
    siUnits: new Set(["m^2", "cm^2", "mm^2"]),
    defaultSiAlt: "m^2",
    defaultImperialAlt: "ft^2",
  },
  density: {
    canonicalUnit: "kg/m^3",
    factorsToSi: {
      "kg/m^3": 1.0,
      "g/cm^3": 1_000.0,
      "lb/ft^3": 16.018463373960142,
      sg: 1_000.0,
    },
    siUnits: new Set(["kg/m^3", "g/cm^3", "sg"]),
    defaultSiAlt: "kg/m^3",
    defaultImperialAlt: "lb/ft^3",
  },
  volumetric_flow: {
    canonicalUnit: "m^3/s",
    factorsToSi: {
      "m^3/s": 1.0,
      "L/s": 0.001,
      "L/min": 0.001 / 60.0,
      "m^3/h": 1.0 / 3600.0,
      GPM: 6.30901964e-5,
      CFM: 0.0004719474432,
    },
    siUnits: new Set(["m^3/s", "L/s", "L/min", "m^3/h"]),
    defaultSiAlt: "L/s",
    defaultImperialAlt: "GPM",
  },
  velocity: {
    canonicalUnit: "m/s",
    factorsToSi: {
      "m/s": 1.0,
      "ft/s": 0.3048,
      "km/h": 1.0 / 3.6,
      mph: 0.44704,
    },
    siUnits: new Set(["m/s", "km/h"]),
    defaultSiAlt: "m/s",
    defaultImperialAlt: "ft/s",
  },
  power: {
    canonicalUnit: "W",
    factorsToSi: {
      W: 1.0,
      kW: 1_000.0,
      MW: 1_000_000.0,
      hp: 745.6998715822702,
      "BTU/h": 0.2930710701722222,
    },
    siUnits: new Set(["W", "kW", "MW"]),
    defaultSiAlt: "kW",
    defaultImperialAlt: "hp",
  },
  torque: {
    canonicalUnit: "N·m",
    factorsToSi: {
      "N·m": 1.0,
      Nm: 1.0,
      "kN·m": 1_000.0,
      "lb·ft": 1.3558179483314004,
      "lb·in": 0.1129848290276167,
    },
    siUnits: new Set(["N·m", "Nm", "kN·m"]),
    defaultSiAlt: "N·m",
    defaultImperialAlt: "lb·ft",
  },
  angular_speed: {
    canonicalUnit: "rpm",
    factorsToSi: {
      rpm: 1.0,
      "rad/s": 60.0 / (2.0 * Math.PI),
    },
    siUnits: new Set(["rad/s"]),
    defaultSiAlt: "rad/s",
    defaultImperialAlt: "rpm",
  },
  force: {
    canonicalUnit: "N",
    factorsToSi: {
      N: 1.0,
      kN: 1_000.0,
      lbf: 4.4482216152605,
    },
    siUnits: new Set(["N", "kN"]),
    defaultSiAlt: "N",
    defaultImperialAlt: "lbf",
  },
  mass: {
    canonicalUnit: "kg",
    factorsToSi: {
      kg: 1.0,
      g: 0.001,
      lb: 0.45359237,
    },
    siUnits: new Set(["kg", "g"]),
    defaultSiAlt: "kg",
    defaultImperialAlt: "lb",
  },
};

const TEMPERATURE_UNITS = new Set(["K", "C", "F", "R"]);

export function getCanonicalSiUnit(dimension: UnitDimension): string {
  if (dimension === "temperature") return "K";
  return LINEAR_DIMENSIONS[dimension].canonicalUnit;
}

export function isSupportedUnit(
  dimension: UnitDimension,
  unit: string,
): boolean {
  if (dimension === "temperature") return TEMPERATURE_UNITS.has(unit);
  return Object.prototype.hasOwnProperty.call(
    LINEAR_DIMENSIONS[dimension].factorsToSi,
    unit,
  );
}

export function toCanonicalSi(
  dimension: UnitDimension,
  value: number,
  unit: string,
): number {
  if (!Number.isFinite(value)) {
    throw new UnitConversionError(
      `Non-finite numeric value for unit '${unit}'.`,
    );
  }
  if (dimension === "temperature") {
    switch (unit) {
      case "K":
        return value;
      case "C":
        return value + 273.15;
      case "F":
        return (value - 32.0) * (5.0 / 9.0) + 273.15;
      case "R":
        return value * (5.0 / 9.0);
      default:
        throw new UnitConversionError(
          `Unsupported temperature unit '${unit}'.`,
        );
    }
  }

  const table = LINEAR_DIMENSIONS[dimension];
  const factor = table.factorsToSi[unit];
  if (factor === undefined) {
    throw new UnitConversionError(
      `Unsupported ${dimension} unit '${unit}'. Allowed: ${
        Object.keys(table.factorsToSi).join(", ")
      }`,
    );
  }
  return value * factor;
}

export function fromCanonicalSi(
  dimension: UnitDimension,
  siValue: number,
  targetUnit: string,
): number {
  if (!Number.isFinite(siValue)) {
    throw new UnitConversionError(
      `Non-finite SI value when converting to '${targetUnit}'.`,
    );
  }
  if (dimension === "temperature") {
    switch (targetUnit) {
      case "K":
        return siValue;
      case "C":
        return siValue - 273.15;
      case "F":
        return (siValue - 273.15) * (9.0 / 5.0) + 32.0;
      case "R":
        return siValue * (9.0 / 5.0);
      default:
        throw new UnitConversionError(
          `Unsupported temperature unit '${targetUnit}'.`,
        );
    }
  }

  const table = LINEAR_DIMENSIONS[dimension];
  const factor = table.factorsToSi[targetUnit];
  if (factor === undefined) {
    throw new UnitConversionError(
      `Unsupported ${dimension} unit '${targetUnit}'. Allowed: ${
        Object.keys(table.factorsToSi).join(", ")
      }`,
    );
  }
  return siValue / factor;
}

export function getAlternateDisplayUnit(
  dimension: UnitDimension,
  primaryUnit: string,
): string {
  if (dimension === "temperature") {
    return primaryUnit === "C" || primaryUnit === "K" ? "F" : "C";
  }
  const table = LINEAR_DIMENSIONS[dimension];
  return table.siUnits.has(primaryUnit)
    ? table.defaultImperialAlt
    : table.defaultSiAlt;
}
