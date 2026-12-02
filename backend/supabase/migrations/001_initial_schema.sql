-- 001_initial_schema.sql
-- EngiCalc 3NF PostgreSQL Reference Schema & Row-Level Security
-- Stateless Backend: ZERO user calculation logs, profiles, or passwords.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 0. Central Dataset Registry & Interpolation Bounds Metadata
CREATE TABLE public.dataset_metadata (
    slug TEXT PRIMARY KEY,
    display_name TEXT NOT NULL,
    category_number INT NOT NULL CHECK (category_number BETWEEN 1 AND 7),
    linked_module TEXT NULL,
    source_standard TEXT NOT NULL,
    version INT NOT NULL DEFAULT 1,
    supports_interpolation BOOLEAN NOT NULL DEFAULT FALSE,
    min_temp_c DOUBLE PRECISION NULL,
    max_temp_c DOUBLE PRECISION NULL,
    min_pressure_kpa DOUBLE PRECISION NULL,
    max_pressure_kpa DOUBLE PRECISION NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 1. Standard Fluid Densities (Linked to Module 1: Pressure & Hydraulic Head)
CREATE TABLE public.fluid_densities (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    fluid_name TEXT NOT NULL,
    condition_label TEXT NOT NULL,
    density_kg_m3 DOUBLE PRECISION NOT NULL CHECK (density_kg_m3 > 0),
    specific_gravity DOUBLE PRECISION NOT NULL CHECK (specific_gravity > 0),
    source_standard TEXT NOT NULL DEFAULT 'ASHRAE Fundamentals'
);

-- 2. ASME Pipe Schedules (Linked to Module 2: Flow Rate & Velocity)
CREATE TABLE public.asme_pipe_schedules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nominal_pipe_size TEXT NOT NULL,
    nps_inches DOUBLE PRECISION NOT NULL CHECK (nps_inches > 0),
    schedule TEXT NOT NULL,
    outer_diameter_mm DOUBLE PRECISION NOT NULL CHECK (outer_diameter_mm > 0),
    wall_thickness_mm DOUBLE PRECISION NOT NULL CHECK (wall_thickness_mm > 0),
    inner_diameter_mm DOUBLE PRECISION NOT NULL CHECK (inner_diameter_mm > 0),
    internal_area_m2 DOUBLE PRECISION NOT NULL CHECK (internal_area_m2 > 0),
    source_standard TEXT NOT NULL DEFAULT 'ASME B36.10M',
    UNIQUE (nominal_pipe_size, schedule)
);

-- 3. 1D Saturated Steam P-T Table (Linked to Module 4 & /v1/interpolate)
CREATE TABLE public.saturated_steam_pt (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    temp_c DOUBLE PRECISION NOT NULL UNIQUE,
    pressure_kpa DOUBLE PRECISION NOT NULL CHECK (pressure_kpa > 0),
    hf_kj_kg DOUBLE PRECISION NULL,
    hg_kj_kg DOUBLE PRECISION NULL,
    source_standard TEXT NOT NULL DEFAULT 'ASME Steam Tables'
);
CREATE INDEX idx_steam_temp ON public.saturated_steam_pt(temp_c);
CREATE INDEX idx_steam_pressure ON public.saturated_steam_pt(pressure_kpa);

-- 4. 1D Refrigerant P-T Table (Linked to Module 4 & /v1/interpolate)
CREATE TABLE public.refrigerant_pt (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    refrigerant_code TEXT NOT NULL,
    temp_c DOUBLE PRECISION NOT NULL,
    pressure_kpa DOUBLE PRECISION NOT NULL CHECK (pressure_kpa > 0),
    source_standard TEXT NOT NULL DEFAULT 'ASHRAE Fundamentals',
    UNIQUE (refrigerant_code, temp_c)
);
CREATE INDEX idx_ref_code_temp ON public.refrigerant_pt(refrigerant_code, temp_c);
CREATE INDEX idx_ref_code_pressure ON public.refrigerant_pt(refrigerant_code, pressure_kpa);

-- 5. Belt & Bearing Fit Tolerances (Linked to Module 3 & Reference Library)
CREATE TABLE public.belt_bearing_tolerances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    component_type TEXT NOT NULL CHECK (component_type IN ('V_BELT_SHEAVE', 'BEARING_SHAFT_FIT')),
    designation TEXT NOT NULL,
    nominal_size_range_mm TEXT NOT NULL,
    tolerance_min_mm DOUBLE PRECISION NOT NULL,
    tolerance_max_mm DOUBLE PRECISION NOT NULL,
    recommended_application TEXT NOT NULL,
    source_standard TEXT NOT NULL DEFAULT 'ISO 286 / RMA IP-20'
);

-- 6. Material Yield Strengths (Linked to Module 5: Axial Stress & Factor of Safety)
CREATE TABLE public.material_yield_strengths (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    material_name TEXT NOT NULL,
    grade_standard TEXT NOT NULL,
    yield_strength_mpa DOUBLE PRECISION NOT NULL CHECK (yield_strength_mpa > 0),
    ultimate_tensile_mpa DOUBLE PRECISION NOT NULL CHECK (ultimate_tensile_mpa > 0),
    elastic_modulus_gpa DOUBLE PRECISION NOT NULL CHECK (elastic_modulus_gpa > 0),
    source_standard TEXT NOT NULL DEFAULT 'ASM / ASTM Standards'
);

-- 7A. Fastener Torque Specifications (Standalone Reference Library Table)
CREATE TABLE public.fastener_torques (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    standard_system TEXT NOT NULL CHECK (standard_system IN ('METRIC_ISO', 'IMPERIAL_SAE')),
    thread_size TEXT NOT NULL,
    property_class_or_grade TEXT NOT NULL,
    dry_torque_nm DOUBLE PRECISION NOT NULL CHECK (dry_torque_nm > 0),
    lubricated_torque_nm DOUBLE PRECISION NOT NULL CHECK (lubricated_torque_nm > 0),
    proof_load_kn DOUBLE PRECISION NULL,
    source_standard TEXT NOT NULL DEFAULT 'ISO 898-1 / SAE J429'
);

-- 7B. Duct Friction Reference Data (Standalone Reference Library Table)
CREATE TABLE public.duct_friction (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    duct_material TEXT NOT NULL,
    equivalent_diameter_mm DOUBLE PRECISION NOT NULL CHECK (equivalent_diameter_mm > 0),
    airflow_l_s DOUBLE PRECISION NOT NULL CHECK (airflow_l_s > 0),
    velocity_m_s DOUBLE PRECISION NOT NULL CHECK (velocity_m_s > 0),
    friction_loss_pa_per_m DOUBLE PRECISION NOT NULL CHECK (friction_loss_pa_per_m > 0),
    source_standard TEXT NOT NULL DEFAULT 'ASHRAE Duct Fitting & Friction'
);

-- Row-Level Security: Read-Only Access for Authenticated Users
ALTER TABLE public.dataset_metadata ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fluid_densities ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.asme_pipe_schedules ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.saturated_steam_pt ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.refrigerant_pt ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.belt_bearing_tolerances ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.material_yield_strengths ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.fastener_torques ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.duct_friction ENABLE ROW LEVEL SECURITY;

DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'dataset_metadata',
        'fluid_densities',
        'asme_pipe_schedules',
        'saturated_steam_pt',
        'refrigerant_pt',
        'belt_bearing_tolerances',
        'material_yield_strengths',
        'fastener_torques',
        'duct_friction'
    ] LOOP
        EXECUTE format(
            'CREATE POLICY "Allow authenticated read on %I" ON public.%I FOR SELECT TO authenticated USING (true);',
            tbl, tbl
        );
    END LOOP;
END $$;
