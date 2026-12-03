import { assertAlmostEquals, assertEquals, assertThrows } from "@std/assert";
import {
  fromCanonicalSi,
  getAlternateDisplayUnit,
  getCanonicalSiUnit,
  toCanonicalSi,
  UnitConversionError,
} from "./units.ts";

Deno.test("units: normalizes and denormalizes pressure units accurately", () => {
  assertAlmostEquals(
    toCanonicalSi("pressure", 14.6959488, "psi"),
    101325,
    1e-1,
  );
  assertAlmostEquals(toCanonicalSi("pressure", 1, "bar"), 100000, 1e-9);
  assertAlmostEquals(toCanonicalSi("pressure", 100, "kPa"), 100000, 1e-9);
  assertAlmostEquals(toCanonicalSi("pressure", 1, "atm"), 101325, 1e-9);
  assertAlmostEquals(
    fromCanonicalSi("pressure", 6894.757293168, "psi"),
    1.0,
    1e-9,
  );
  assertAlmostEquals(fromCanonicalSi("pressure", 100000, "kPa"), 100.0, 1e-9);
});

Deno.test("units: normalizes and denormalizes length and density units accurately", () => {
  assertAlmostEquals(toCanonicalSi("length", 10, "ft"), 3.048, 1e-9);
  assertAlmostEquals(toCanonicalSi("length", 12, "in"), 0.3048, 1e-9);
  assertAlmostEquals(fromCanonicalSi("length", 3.048, "ft"), 10.0, 1e-9);

  assertAlmostEquals(
    toCanonicalSi("density", 62.42796, "lb/ft^3"),
    1000.0,
    1e-2,
  );
  assertAlmostEquals(toCanonicalSi("density", 1.0, "sg"), 1000.0, 1e-9);
  assertAlmostEquals(fromCanonicalSi("density", 1000.0, "g/cm^3"), 1.0, 1e-9);
  assertAlmostEquals(
    fromCanonicalSi("density", 998.2, "lb/ft^3"),
    62.31559,
    1e-4,
  );
});

Deno.test("units: handles non-linear temperature scales and Phase 3 dimensions", () => {
  assertAlmostEquals(toCanonicalSi("temperature", 100, "C"), 373.15, 1e-9);
  assertAlmostEquals(toCanonicalSi("temperature", 212, "F"), 373.15, 1e-9);
  assertAlmostEquals(fromCanonicalSi("temperature", 273.15, "F"), 32.0, 1e-9);
  assertAlmostEquals(
    toCanonicalSi("volumetric_flow", 250, "GPM"),
    0.0157725491,
    1e-9,
  );
  assertAlmostEquals(toCanonicalSi("power", 1, "hp"), 745.6998715822702, 1e-9);
});

Deno.test("units: rejects unsupported units and exposes canonical/alternate helpers", () => {
  assertThrows(
    () => toCanonicalSi("pressure", 10, "slugs"),
    UnitConversionError,
  );
  assertThrows(
    () => fromCanonicalSi("length", 10, "psi"),
    UnitConversionError,
  );
  assertEquals(getCanonicalSiUnit("pressure"), "Pa");
  assertEquals(getCanonicalSiUnit("length"), "m");
  assertEquals(getCanonicalSiUnit("density"), "kg/m^3");

  assertEquals(getAlternateDisplayUnit("pressure", "kPa"), "psi");
  assertEquals(getAlternateDisplayUnit("pressure", "psi"), "kPa");
  assertEquals(getAlternateDisplayUnit("length", "m"), "ft");
  assertEquals(getAlternateDisplayUnit("length", "ft"), "m");
  assertEquals(getAlternateDisplayUnit("density", "kg/m^3"), "lb/ft^3");
  assertEquals(getAlternateDisplayUnit("density", "lb/ft^3"), "kg/m^3");
});
