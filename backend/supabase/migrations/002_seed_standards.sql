-- 002_seed_standards.sql
-- Verified ASME / ASHRAE / ASTM / ISO Reference Data & Dataset Bounds Metadata

-- 0. Dataset Metadata Registry
INSERT INTO public.dataset_metadata (
    slug,
    display_name,
    category_number,
    linked_module,
    source_standard,
    version,
    supports_interpolation,
    min_temp_c,
    max_temp_c,
    min_pressure_kpa,
    max_pressure_kpa
) VALUES
    ('fluid_densities', 'Standard Fluid Densities', 1, 'pressure_head', 'ASHRAE Fundamentals / Perry''s Handbook', 1, FALSE, NULL, NULL, NULL, NULL),
    ('asme_pipe_schedules', 'ASME Pipe Schedules (Sch 40 / 80)', 2, 'flow_velocity', 'ASME B36.10M', 1, FALSE, NULL, NULL, NULL, NULL),
    ('saturated_steam_pt', '1D Saturated Steam P-T Table', 3, 'heat_transfer', 'ASME Steam Tables (4th Ed.)', 1, TRUE, 0.01, 373.95, 0.6117, 22064.0),
    ('refrigerant_pt', '1D Refrigerant P-T Table (R-134a / R-410A)', 4, 'heat_transfer', 'ASHRAE Fundamentals (2021)', 1, TRUE, -20.0, 60.0, 132.73, 3055.9),
    ('belt_bearing_tolerances', 'Belt & Bearing Fit Tolerances', 5, 'power_torque_rpm', 'ISO 286 / RMA IP-20', 1, FALSE, NULL, NULL, NULL, NULL),
    ('material_yield_strengths', 'Material Yield Strengths', 6, 'axial_stress_fos', 'ASM / ASTM Standards', 1, FALSE, NULL, NULL, NULL, NULL),
    ('fastener_torques', 'Fastener Torque Specifications', 7, NULL, 'ISO 898-1 / SAE J429', 1, FALSE, NULL, NULL, NULL, NULL),
    ('duct_friction', 'Duct Friction Reference Data', 7, NULL, 'ASHRAE Duct Fitting & Friction', 1, FALSE, NULL, NULL, NULL, NULL)
ON CONFLICT (slug) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    category_number = EXCLUDED.category_number,
    linked_module = EXCLUDED.linked_module,
    source_standard = EXCLUDED.source_standard,
    version = EXCLUDED.version,
    supports_interpolation = EXCLUDED.supports_interpolation,
    min_temp_c = EXCLUDED.min_temp_c,
    max_temp_c = EXCLUDED.max_temp_c,
    min_pressure_kpa = EXCLUDED.min_pressure_kpa,
    max_pressure_kpa = EXCLUDED.max_pressure_kpa,
    updated_at = NOW();

-- 1. Standard Fluid Densities (Module 1: pressure_head)
INSERT INTO public.fluid_densities (fluid_name, condition_label, density_kg_m3, specific_gravity, source_standard) VALUES
    ('Water (Fresh)', 'Liquid at 4°C, 1 atm', 1000.0, 1.0000, 'ASHRAE Fundamentals'),
    ('Water (Fresh)', 'Liquid at 20°C, 1 atm', 998.2, 0.9982, 'ASHRAE Fundamentals'),
    ('Water (Fresh)', 'Liquid at 60°C, 1 atm', 983.2, 0.9832, 'ASHRAE Fundamentals'),
    ('Water (Fresh)', 'Liquid at 100°C, 1 atm', 958.4, 0.9584, 'ASHRAE Fundamentals'),
    ('Seawater (3.5% Salinity)', 'Liquid at 20°C, 1 atm', 1025.0, 1.0250, 'ASHRAE Fundamentals'),
    ('Diesel Fuel (No. 2)', 'Liquid at 15°C, 1 atm', 850.0, 0.8500, 'Perry''s Chemical Engineers'' Handbook'),
    ('Gasoline (Automotive)', 'Liquid at 15°C, 1 atm', 740.0, 0.7400, 'Perry''s Chemical Engineers'' Handbook'),
    ('Lubricating Oil (SAE 30)', 'Liquid at 20°C, 1 atm', 880.0, 0.8800, 'ASHRAE Fundamentals'),
    ('Hydraulic Oil (ISO VG 46)', 'Liquid at 20°C, 1 atm', 872.0, 0.8720, 'ISO 3448 / Hydraulic Reference'),
    ('Ethylene Glycol (50% Aqueous)', 'Liquid at 20°C, 1 atm', 1072.0, 1.0720, 'ASHRAE Fundamentals'),
    ('Glycerin', 'Liquid at 20°C, 1 atm', 1261.0, 1.2610, 'Perry''s Chemical Engineers'' Handbook'),
    ('Mercury', 'Liquid at 20°C, 1 atm', 13546.0, 13.5460, 'ASME / NIST Reference'),
    ('Air (Dry)', 'Gas at 20°C, 1 atm', 1.204, 0.001204, 'ASHRAE Fundamentals');

-- 2. ASME Pipe Schedules (Module 2: flow_velocity)
INSERT INTO public.asme_pipe_schedules (
    nominal_pipe_size, nps_inches, schedule, outer_diameter_mm, wall_thickness_mm, inner_diameter_mm, internal_area_m2, source_standard
) VALUES
    ('1/2"', 0.5, 'Sch 40', 21.34, 2.77, 15.80, 0.00019607, 'ASME B36.10M'),
    ('1/2"', 0.5, 'Sch 80', 21.34, 3.73, 13.88, 0.00015131, 'ASME B36.10M'),
    ('1"', 1.0, 'Sch 40', 33.40, 3.38, 26.64, 0.00055739, 'ASME B36.10M'),
    ('1"', 1.0, 'Sch 80', 33.40, 4.55, 24.30, 0.00046377, 'ASME B36.10M'),
    ('2"', 2.0, 'Sch 40', 60.33, 3.91, 52.51, 0.00216560, 'ASME B36.10M'),
    ('2"', 2.0, 'Sch 80', 60.33, 5.54, 49.25, 0.00190500, 'ASME B36.10M'),
    ('4"', 4.0, 'Sch 40', 114.30, 6.02, 102.26, 0.00821300, 'ASME B36.10M'),
    ('4"', 4.0, 'Sch 80', 114.30, 8.56, 97.18, 0.00741730, 'ASME B36.10M'),
    ('6"', 6.0, 'Sch 40', 168.28, 7.11, 154.06, 0.01864100, 'ASME B36.10M'),
    ('6"', 6.0, 'Sch 80', 168.28, 10.97, 146.34, 0.01682000, 'ASME B36.10M'),
    ('8"', 8.0, 'Sch 40', 219.08, 8.18, 202.72, 0.03227500, 'ASME B36.10M'),
    ('12"', 12.0, 'Sch 40', 323.85, 10.31, 303.23, 0.07221600, 'ASME B36.10M')
ON CONFLICT (nominal_pipe_size, schedule) DO NOTHING;

-- 3. 1D Saturated Steam P-T Table (Module 4 & /v1/interpolate)
INSERT INTO public.saturated_steam_pt (temp_c, pressure_kpa, hf_kj_kg, hg_kj_kg, source_standard) VALUES
    (0.01, 0.6117, 0.00, 2500.9, 'ASME Steam Tables'),
    (10.0, 1.2281, 42.02, 2519.2, 'ASME Steam Tables'),
    (20.0, 2.3392, 83.91, 2537.4, 'ASME Steam Tables'),
    (30.0, 4.2469, 125.74, 2555.6, 'ASME Steam Tables'),
    (40.0, 7.3851, 167.53, 2573.5, 'ASME Steam Tables'),
    (50.0, 12.352, 209.34, 2591.3, 'ASME Steam Tables'),
    (60.0, 19.947, 251.18, 2608.8, 'ASME Steam Tables'),
    (80.0, 47.416, 335.02, 2643.0, 'ASME Steam Tables'),
    (100.0, 101.42, 419.17, 2675.6, 'ASME Steam Tables'),
    (120.0, 198.67, 503.81, 2706.0, 'ASME Steam Tables'),
    (140.0, 361.53, 589.16, 2733.5, 'ASME Steam Tables'),
    (145.0, 415.68, 610.64, 2739.8, 'ASME Steam Tables'),
    (150.0, 476.16, 632.18, 2745.9, 'ASME Steam Tables'),
    (175.0, 892.60, 741.07, 2773.1, 'ASME Steam Tables'),
    (200.0, 1554.9, 852.26, 2792.0, 'ASME Steam Tables'),
    (250.0, 3976.2, 1085.7, 2800.9, 'ASME Steam Tables'),
    (300.0, 8587.9, 1344.8, 2749.6, 'ASME Steam Tables'),
    (350.0, 16529.0, 1670.9, 2563.6, 'ASME Steam Tables'),
    (373.95, 22064.0, 2084.3, 2084.3, 'ASME Steam Tables')
ON CONFLICT (temp_c) DO NOTHING;

-- 4. 1D Refrigerant P-T Table (Module 4 & /v1/interpolate)
INSERT INTO public.refrigerant_pt (refrigerant_code, temp_c, pressure_kpa, source_standard) VALUES
    ('R-134a', -20.0, 132.73, 'ASHRAE Fundamentals'),
    ('R-134a', -10.0, 200.60, 'ASHRAE Fundamentals'),
    ('R-134a', 0.0, 292.82, 'ASHRAE Fundamentals'),
    ('R-134a', 10.0, 414.61, 'ASHRAE Fundamentals'),
    ('R-134a', 20.0, 571.71, 'ASHRAE Fundamentals'),
    ('R-134a', 30.0, 770.20, 'ASHRAE Fundamentals'),
    ('R-134a', 40.0, 1016.6, 'ASHRAE Fundamentals'),
    ('R-134a', 50.0, 1317.9, 'ASHRAE Fundamentals'),
    ('R-134a', 60.0, 1681.8, 'ASHRAE Fundamentals'),
    ('R-410A', -20.0, 399.6, 'ASHRAE Fundamentals'),
    ('R-410A', -10.0, 573.1, 'ASHRAE Fundamentals'),
    ('R-410A', 0.0, 798.7, 'ASHRAE Fundamentals'),
    ('R-410A', 10.0, 1085.9, 'ASHRAE Fundamentals'),
    ('R-410A', 20.0, 1444.2, 'ASHRAE Fundamentals'),
    ('R-410A', 30.0, 1884.1, 'ASHRAE Fundamentals'),
    ('R-410A', 40.0, 2417.0, 'ASHRAE Fundamentals'),
    ('R-410A', 50.0, 3055.9, 'ASHRAE Fundamentals')
ON CONFLICT (refrigerant_code, temp_c) DO NOTHING;

-- 5. Belt & Bearing Fit Tolerances (Module 3 & Reference Library)
INSERT INTO public.belt_bearing_tolerances (
    component_type, designation, nominal_size_range_mm, tolerance_min_mm, tolerance_max_mm, recommended_application, source_standard
) VALUES
    ('V_BELT_SHEAVE', 'Section A Classical Sheave', '75 - 300', -0.25, 0.25, 'Light-duty fractional to 7.5 kW HVAC fans and pumps', 'RMA IP-20'),
    ('V_BELT_SHEAVE', 'Section B Classical Sheave', '125 - 500', -0.30, 0.30, 'Medium-duty industrial blowers and compressors', 'RMA IP-20'),
    ('V_BELT_SHEAVE', '3V Narrow V-Belt Sheave', '67 - 355', -0.20, 0.20, 'Compact high-speed motor drives', 'RMA IP-22'),
    ('BEARING_SHAFT_FIT', 'ISO h6 Shaft / H7 Housing', '18 - 30', -0.013, 0.021, 'General sliding clearance fit for light radial loads', 'ISO 286-2'),
    ('BEARING_SHAFT_FIT', 'ISO k5 Shaft Interference', '30 - 50', 0.002, 0.013, 'Rotating inner-ring ball bearings under normal loads', 'ISO 286-2'),
    ('BEARING_SHAFT_FIT', 'ISO m5 Shaft Interference', '50 - 80', 0.011, 0.024, 'Heavy-duty electric motor & centrifugal pump shafts', 'ISO 286-2');

-- 6. Material Yield Strengths (Module 5: axial_stress_fos)
INSERT INTO public.material_yield_strengths (
    material_name, grade_standard, yield_strength_mpa, ultimate_tensile_mpa, elastic_modulus_gpa, source_standard
) VALUES
    ('ASTM A36 Structural Steel', 'ASTM A36', 250.0, 400.0, 200.0, 'ASTM A36 / ASM'),
    ('AISI 1020 Cold-Drawn Steel', 'AISI 1020', 350.0, 420.0, 205.0, 'ASM Metals Handbook'),
    ('AISI 1045 Hot-Rolled Steel', 'AISI 1045', 310.0, 565.0, 205.0, 'ASM Metals Handbook'),
    ('AISI 4140 Annealed Alloy Steel', 'AISI 4140', 415.0, 655.0, 210.0, 'ASM Metals Handbook'),
    ('304 Austenitic Stainless Steel', 'ASTM A240 304', 215.0, 505.0, 193.0, 'ASTM A240'),
    ('316L Stainless Steel', 'ASTM A240 316L', 170.0, 485.0, 193.0, 'ASTM A240'),
    ('6061-T6 Aluminum Alloy', 'ASTM B209 6061-T6', 276.0, 310.0, 68.9, 'ASM / Aluminum Assoc.'),
    ('C36000 Free-Cutting Brass', 'ASTM B16', 310.0, 400.0, 97.0, 'ASTM B16');

-- 7A. Fastener Torque Specifications (Standalone Reference Library)
INSERT INTO public.fastener_torques (
    standard_system, thread_size, property_class_or_grade, dry_torque_nm, lubricated_torque_nm, proof_load_kn, source_standard
) VALUES
    ('METRIC_ISO', 'M6 x 1.0', 'Class 8.8', 10.4, 7.8, 11.6, 'ISO 898-1'),
    ('METRIC_ISO', 'M8 x 1.25', 'Class 8.8', 25.0, 18.8, 21.2, 'ISO 898-1'),
    ('METRIC_ISO', 'M10 x 1.5', 'Class 8.8', 49.0, 36.8, 33.7, 'ISO 898-1'),
    ('METRIC_ISO', 'M12 x 1.75', 'Class 8.8', 85.0, 63.8, 48.9, 'ISO 898-1'),
    ('METRIC_ISO', 'M16 x 2.0', 'Class 10.9', 300.0, 225.0, 130.0, 'ISO 898-1'),
    ('IMPERIAL_SAE', '3/8"-16 UNC', 'SAE Grade 5', 42.0, 31.5, 26.2, 'SAE J429'),
    ('IMPERIAL_SAE', '1/2"-13 UNC', 'SAE Grade 5', 102.0, 76.5, 48.0, 'SAE J429'),
    ('IMPERIAL_SAE', '5/8"-11 UNC', 'SAE Grade 8', 289.0, 217.0, 101.0, 'SAE J429');

-- 7B. Duct Friction Reference Data (Standalone Reference Library)
INSERT INTO public.duct_friction (
    duct_material, equivalent_diameter_mm, airflow_l_s, velocity_m_s, friction_loss_pa_per_m, source_standard
) VALUES
    ('Galvanized Steel (Standard)', 200.0, 150.0, 4.77, 1.35, 'ASHRAE Duct Fitting & Friction'),
    ('Galvanized Steel (Standard)', 250.0, 300.0, 6.11, 1.65, 'ASHRAE Duct Fitting & Friction'),
    ('Galvanized Steel (Standard)', 315.0, 500.0, 6.42, 1.38, 'ASHRAE Duct Fitting & Friction'),
    ('Galvanized Steel (Standard)', 400.0, 900.0, 7.16, 1.27, 'ASHRAE Duct Fitting & Friction'),
    ('Galvanized Steel (Standard)', 500.0, 1600.0, 8.15, 1.25, 'ASHRAE Duct Fitting & Friction'),
    ('Galvanized Steel (Standard)', 630.0, 2800.0, 8.98, 1.15, 'ASHRAE Duct Fitting & Friction');
