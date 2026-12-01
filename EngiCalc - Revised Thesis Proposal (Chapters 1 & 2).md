# **SOUTHERN CITY COLLEGES**

# **DEPARTMENT OF COMPUTING STUDIES**

## **THESIS TITLE PROPOSAL**

# **EngiCalc: A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations**

**PROPONENTS:**

* ACOYADO, JOHN PAUL T.  
* ALIA, MARVIN C.  
* CAERLANG, ADRIAN CARL P.  
* ORTEGA, JAYVIE D.

**INSTITUTION:** Southern City Colleges  
**DEPARTMENT:** Department of Computing Studies  
**LOCATION:** Pilar Street, Zamboanga City

---

# **CHAPTER 1: INTRODUCTION**

# **1\. Proposed Title and Research Overview**

Proposed Title: EngiCalc: A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations

EngiCalc is a cloud-based mobile computation and engineering reference system designed to streamline on-site technical calculations and standard table lookups for field mechanical engineers. Built on a decoupled client-server architecture, the system integrates a native Android mobile client (Kotlin) with a centralized RESTful backend (Supabase Edge Functions in TypeScript) and a normalized PostgreSQL relational database housing seven curated industry-standard mechanical reference datasets: Standard Fluid Densities, ASME Pipe Schedules, 1D Saturated Steam Pressure–Temperature (P–T) Tables, 1D Refrigerant P–T Tables, Material Yield Strengths, Belt and Bearing Fit Tolerances, and Fastener Torque and Duct Friction Reference Standards.

Rather than relying on fragmented web utilities or manual handbook cross-referencing, engineers authenticate via Google OAuth 2.0 to access five deterministic, closed-form calculation modules that automatically convert mixed SI and Imperial units, inject selected relational table parameters directly into algebraic solvers, and execute bounded 1D linear interpolation for intermediate saturated steam and refrigerant values. To balance computational integrity with practical field usability, the cloud backend operates statelessly—enforcing a single source of truth without storing persistent user records or cloud-synced calculation histories—while the native Android client maintains an on-device local cache (Room/SQLite) of previously retrieved reference datasets and up to 20 recent local calculation results for read-only access in low-connectivity field environments. Through iterative prototyping, numerical benchmark verification against published ASME and ASHRAE standards, and software quality evaluation under the ISO/IEC 25010 framework, this study delivers a verifiable, realistic, and user-centric computational tool for modern field mechanical operations.

# **2\. Background of the Study**

Field mechanical engineers regularly perform on-site technical computations and consult standardized engineering tables during equipment commissioning, inspection, and maintenance. Routine field tasks—such as converting gauge pressure to hydraulic head, verifying pipe flow velocity across standard pipe schedules, determining shaft power-torque-RPM and pulley transmission relationships, checking refrigerant or steam saturation pressure-temperature limits, and verifying material factors of safety or fastener torque specifications—demand rapid and verifiable precision.

In current field workflows, practitioners often rely on fragmented web utilities (such as WolframAlpha and The Engineering ToolBox) or physical reference manuals. Static web repositories separate lookup charts from calculation tools, requiring engineers to manually transcribe values across screens, whereas physical handbooks slow down on-site verification and introduce manual linear interpolation errors.

To eliminate manual cross-referencing and ensure computational consistency, this study proposes EngiCalc, a cloud-based client-server mobile computation and reference system for field mechanical operations. By hosting verified mechanical reference standards and a deterministic computation engine on a centralized backend server exposed via RESTful APIs, the system guarantees a single source of truth, injects selected reference table parameters directly into algebraic equations, and executes bounded 1D linear interpolation on demand. Furthermore, by pairing the stateless cloud backend with a native Android client that caches retrieved reference datasets and up to 20 recent device-local calculation results, engineers retain read-only access to reference standards and past results even during intermittent connectivity in mechanical rooms or remote sites.

# **3\. Statement of the Problem**

Field mechanical engineers experience workflow delays and manual transcription errors when relying on disconnected reference tables and standalone calculation utilities. Specifically, this study seeks to answer the following questions:

1. How can a centralized client-server architecture be designed to store, validate, and serve seven curated mechanical engineering reference datasets (Standard Fluid Densities, ASME Pipe Schedules, 1D Saturated Steam P–T Tables, 1D Refrigerant P–T Tables, Material Yield Strengths, Belt/Bearing Fit Tolerances, and Fastener Torque/Duct Friction Standards) via RESTful APIs?  
2. How can a server-side deterministic computation engine be developed to integrate mixed SI/Imperial unit normalization, relational table parameter injection, and bounded 1D linear interpolation into closed-form bidirectional algebraic solvers across five core mechanical modules?  
3. How can an on-device local caching mechanism be implemented in a native Android client to provide read-only offline access to previously retrieved reference datasets and recent device-local calculation results while preserving server-side single-source-of-truth execution?  
4. What is the level of numerical accuracy of the server-side computation engine compared to published ASME and ASHRAE engineering standards, and how usable and functionally suitable is the mobile application based on ISO/IEC 25010 evaluations by practicing mechanical engineers and domain practitioners?

# **4\. Objectives of the Study**

## **General Objective**

To design, develop, and evaluate EngiCalc, a cloud-based mobile computation and reference system featuring server-side relational lookups, bounded 1D linear interpolation, and client-side offline reference caching for field mechanical engineering.

## **Specific Objectives**

1. To design and implement a normalized cloud-hosted PostgreSQL relational database storing curated, range-bounded subsets of seven standard mechanical engineering reference datasets exposed through secure RESTful API endpoints.  
2. To develop a centralized deterministic computation engine (TypeScript Edge Functions) supporting automated mixed SI/Imperial unit conversions, relational parameter injection, bounded 1D linear interpolation, and bidirectional variable solving across five closed-form mechanical calculation modules.  
3. To develop a native Android mobile application (Kotlin and Jetpack Compose) featuring Google OAuth 2.0 authentication, a reference standards library, and on-device local data caching (Room/SQLite) for read-only offline access to cached reference tables and the latest 20 local calculation results.  
4. To validate the numerical accuracy of the computation engine against published ASME and ASHRAE reference benchmarks and evaluate software quality under selected ISO/IEC 25010 characteristics (Functional Suitability, Performance Efficiency, Reliability, and Usability).

# **5\. Scope and Delimitations**

## **Scope**

1. **Cloud-Based Client-Server Architecture with On-Device Read-Only Cache:** A native Android mobile client communicating via HTTPS/RESTful JSON APIs with a stateless Supabase backend (TypeScript Edge Functions and PostgreSQL) protected by Google OAuth 2.0. The backend serves as the single source of truth for live calculations and reference datasets, while the Android client caches retrieved reference datasets and up to 20 recent local calculation results on-device for read-only offline viewing.  
2. **Seven Curated Mechanical Engineering Reference Datasets:** Normalized PostgreSQL tables storing verified subsets of:  
   * Standard Fluid Densities  
   * ASME Pipe Schedules  
   * 1D Saturated Steam P–T Tables  
   * 1D Refrigerant P–T Tables  
   * Material Yield Strengths  
   * Belt and Bearing Fit Tolerances  
   * Standalone Quick-Reference Standards for Fastener Torques and Duct Friction  
3. **Five Closed-Form Calculation Modules:** Server-side algebraic solvers supporting mixed SI/Imperial inputs and bidirectional solving for any single unknown variable:

| Module | Governing Equations & Operations | Linked Reference Dataset |
| :---- | :---- | :---- |
| **Module 1: Pressure & Hydraulic Head** | Multi-unit pressure scaling and static fluid head (\$P \= \\rho \\cdot g \\cdot h\$) | Standard Fluid Densities |
| **Module 2: Flow Rate & Velocity** | Volumetric flow rate and circular pipe flow velocity (\$Q \= A \\cdot v\$, where \$A \= \\frac{\\pi \\cdot d\_{\\text{inner}}^2}{4}\$) | ASME Pipe Schedules (Nominal Pipe Size & Inner Diameter) |
| **Module 3: Power, Torque, & RPM** | Rotational shaft power (\$P \= \\frac{2\\pi \\cdot N \\cdot \\tau}{60}\$) and belt/sheave speed-torque transmission ratio (\$\\frac{N\_{\\text{driven}}}{N\_{\\text{driver}}} \= \\frac{D\_{\\text{driver}}}{D\_{\\text{driven}}}\$) | Belt & Bearing Fit Tolerances |
| **Module 4: Temperature & Steady-State Heat Transfer** | Explicit sub-formula selection for temperature scale conversions (°C, °F, K, °R), sensible heat transfer (\$Q \= m \\cdot c\_p \\cdot \\Delta T\$), 1D steady-state conduction (\$Q \= \\frac{k \\cdot A \\cdot \\Delta T}{d}\$), and 1D steady-state convection (\$Q \= h \\cdot A \\cdot \\Delta T\$) | 1D Saturated Steam & Refrigerant P–T Tables (bounded 1D linear interpolation for saturation lookup and \$\\Delta T\$ boundary injection) |
| **Module 5: Axial Stress & Factor of Safety** | Axial normal stress (\$\\sigma \= \\frac{F}{A}\$) and Factor of Safety (\$\\text{FoS} \= \\frac{\\sigma\_{\\text{yield}}}{\\sigma\_{\\text{working}}}\$) | Material Yield Strengths |

*Note: Fastener Torque Specifications and Duct Friction Data are included in the Reference Standards Library as curated, searchable lookup tables with unit-converted displays, without separate closed-form solver modules.*

## **Delimitations**

1. **Server-Side Statelessness (No Cloud User Storage or Custom Auth):** The cloud backend does not store user calculation histories, project workspaces, multi-device sync states, or custom password credentials. Authentication relies exclusively on Google OAuth 2.0 (with persisted local session tokens on the device), and recent calculation history (up to 20 entries) is stored strictly locally on the Android device.  
2. **Online Requirement for Live Execution (Read-Only Offline Mode):** Because all mathematical solvers and authoritative reference datasets reside on the centralized backend to enforce a single source of truth, executing new calculations requires an active cellular or Wi-Fi connection. When offline, the application disables live calculation execution and operates in Read-Only Cache Mode, allowing engineers to inspect previously cached reference tables and recent local calculation results.  
3. **No Extrapolation Beyond Curated Table Bounds:** The 1D linear interpolation algorithm operates strictly within the minimum and maximum limits recorded in the database metadata; out-of-bounds inputs are rejected with explicit validation warnings rather than extrapolated.  
4. **Exclusion of Advanced Simulations and Multi-Axis Structural Mechanics:** Superheated/subcooled 2D vapor grids, enthalpy-entropy (Mollier) state modeling, Rankine or vapor-compression cycle simulations, transient or 2D/3D heat transfer, multi-axis beam bending moment-of-inertia analysis, FEA, CFD, and 3D CAD modeling are excluded.  
5. **Android Mobile Platform Only:** Native development targets Android smartphones; iOS and standalone desktop applications are excluded.

# **6\. Significance of the Study**

* **Field Mechanical Engineers:** Eliminates the need to carry bulky physical manuals or switch between disconnected web calculators on job sites. Linking verified reference tables directly to bidirectional solvers and bounded 1D interpolation reduces calculation time, prevents manual transcription errors, and preserves offline access to cached standards in signal-restricted mechanical rooms.  
* **Engineering Firms and Contractors:** Provides a centralized, verified single source of truth for standard mechanical formulas and material properties, reducing the risk of improper equipment sizing or material overstressing during field inspections and commissioning.  
* **Mechanical Engineering Students:** Serves as an accessible verification tool for checking manual unit conversions, algebraic rearrangements, and thermodynamic table interpolations against published ASME and ASHRAE standards.  
* **Computer Science Developers and Future Researchers:** Demonstrates a pragmatic hybrid mobile-cloud architecture that combines stateless server-side deterministic computation with lightweight client-side local caching for field reliability.

# **7\. Definition of Terms**

* **1D Linear Interpolation:** A numerical estimation method implemented in the server-side computation engine that calculates intermediate thermodynamic properties (saturation pressure or saturation temperature) between two adjacent data points within bounded single-variable saturated steam and refrigerant lookup tables.  
* **Bidirectional Variable Solving:** A capability of the server-side algebraic solvers allowing field engineers to designate any single variable in a closed-form equation as the unknown target while supplying known values for the remaining variables.  
* **Bounded Table Ranges:** The explicit minimum and maximum numerical limits stored alongside each curated reference dataset in PostgreSQL, beyond which the computation engine rejects inputs with a validation warning instead of performing unverified extrapolation.  
* **Centralized Deterministic Computation Engine:** The server-side calculation service implemented in TypeScript (via Supabase Edge Functions) that executes unit normalization, table parameter injection, bounded 1D interpolation, and closed-form algebraic evaluation consistently, producing identical outputs for identical inputs.  
* **Closed-Form Calculation Modules:** The five core mechanical engineering solvers integrated into the system—Pressure & Hydraulic Head, Flow Rate & Velocity, Power/Torque & RPM, Temperature & Steady-State Heat Transfer, and Axial Stress & Factor of Safety—based on explicit algebraic equations rather than iterative numerical simulations.  
* **Curated Industry Reference Datasets:** Verified subsets of seven standard mechanical engineering reference tables (Standard Fluid Densities, ASME Pipe Schedules, 1D Saturated Steam P–T Tables, 1D Refrigerant P–T Tables, Material Yield Strengths, Belt/Bearing Fit Tolerances, and Fastener Torque/Duct Friction Standards) normalized for fast relational queries.  
* **ISO/IEC 25010:** The international software quality evaluation standard used in this study to assess EngiCalc across four selected quality characteristics: Functional Suitability, Performance Efficiency, Reliability, and Usability.  
* **Mixed SI/Imperial Unit Normalization:** An automated preprocessing step in the computation engine that converts incoming parameters entered in either International System (SI) or Imperial/US Customary units into canonical SI base units prior to equation evaluation.  
* **Native Android Mobile Application:** The client-side mobile application built in Kotlin and Jetpack Compose that provides the user interface for entering parameters, browsing cached reference tables, and viewing computed results.  
* **On-Device Local Data Cache:** The client-side storage layer (implemented via Android Room/SQLite) that persists previously retrieved reference tables and up to 20 recent device-local calculation results for read-only access without active internet connectivity.  
* **RESTful API:** The standardized HTTPS communication interface connecting the native Android client to the Supabase TypeScript computation engine and PostgreSQL database using structured JSON payloads.  
* **Server-Side Stateless Computation:** An architectural design wherein the cloud backend processes each calculation request independently without persisting user calculation logs, project records, or session histories on the server.

---

# **CHAPTER 2: REVIEW OF RELATED LITERATURE AND STUDIES**

# **2.1 Introduction**

This chapter presents a review of related literature, engineering standards, technical studies, and existing software applications relevant to the design and development of EngiCalc: A Cloud-Based Mechanical Engineering Solver and Reference System for Field Operations. It examines foundational concepts in mechanical engineering computations, cloud-based client-server architectures, mobile reference systems, hybrid offline resilience, and existing computational tools to establish the theoretical foundation and research gap addressed by this study.

# **2.2 Mechanical Engineering Computations and Automated Solvers**

Mechanical engineering workflows across thermodynamics, fluid mechanics, heat transfer, and machine design depend on standardized property tables, closed-form governing equations, and consistent unit conversions. According to Çengel and Boles (2019), determining thermodynamic properties—such as saturated steam and refrigerant pressures and temperatures—frequently requires cross-referencing tabulated data and performing linear interpolation when operating states fall between listed table entries. Performing these lookups and interpolations manually in field environments is time-consuming and prone to transcription and arithmetic errors.

Similarly, Incropera et al. (2017) emphasized that heat transfer and fluid flow evaluations rely on coupled algebraic equations and material or fluid properties that complicate manual calculations. To maintain engineering accuracy, field practitioners rely on published benchmarks such as the ASME Boiler and Pressure Vessel Code and Steam Tables (American Society of Mechanical Engineers \[ASME\], 2019\) and the ASHRAE Handbook—Fundamentals (American Society of Heating, Refrigerating and Air-Conditioning Engineers \[ASHRAE\], 2021). Moran et al. (2018) noted that deterministic solvers automating formula evaluation, mixed SI/Imperial unit conversions, and bounded 1D linear interpolation substantially reduce calculation errors and improve engineering productivity.

# **2.3 Cloud-Based Client-Server Systems in Engineering**

Cloud computing provides an effective infrastructure for delivering centralized computational logic and verified engineering datasets to distributed mobile clients. Mell and Grance (2011) of the National Institute of Standards and Technology (NIST) defined cloud computing as a model enabling ubiquitous, on-demand network access to a shared pool of configurable computing resources. Armbrust et al. (2010) explained that centralizing computation rules and reference data on cloud servers allows datasets to be maintained and updated centrally without requiring users to reinstall client software.

In mobile software engineering, Dinh et al. (2013) demonstrated that mobile cloud computing architectures—wherein a lightweight native client communicates with a centralized server via Representational State Transfer Application Programming Interfaces (RESTful APIs)—enhance maintainability, computational consistency, and scalability. For EngiCalc, hosting a normalized PostgreSQL relational database alongside a stateless TypeScript computation engine enforces a single source of truth, ensuring all field personnel compute results from identical, verified reference datasets.

# **2.4 Mobile Reference Systems for Engineers**

Field mechanical engineers frequently operate in industrial plants, mechanical rooms, and construction sites where carrying printed handbooks is impractical. Zhang and Adipat (2005) found that well-structured mobile interfaces improve task efficiency by presenting technical parameters clearly on portable screens. Similarly, Al-Emran et al. (2016) reported that mobile reference applications enhance productivity by providing immediate access to formulas and standards on site.

In the Philippine engineering context, adherence to national and international codes—such as the Philippine Mechanical Engineering Code (Philippine Society of Mechanical Engineers \[PSME\], 2012)—requires rapid on-site verification of pipe schedules, pressure ratings, fastener torque limits, and material tolerances. Integrating relational lookup tables directly into a native Android mobile client eliminates manual handbook cross-referencing and accelerates on-site technical decisions.

# **2.5 Field Operations and Read-Only Offline Resilience**

Field mechanical operations frequently take place in basements, plant rooms, and remote sites with intermittent cellular or Wi-Fi connectivity. Lee et al. (2017) observed that field personnel encounter workflow bottlenecks when digital tools fail to account for on-site signal drops or separate reference tables from calculation workflows. Kim et al. (2020) emphasized that field-oriented engineering tools improve operational reliability when designed around real-world connectivity constraints.

To balance centralized cloud integrity with field practicality, mobile applications can adopt a hybrid read-only caching pattern. By caching previously retrieved reference datasets and up to 20 recent device-local calculation results on the Android device (via Room/SQLite) while keeping live equation execution centralized on the cloud backend, EngiCalc provides uninterrupted read-only reference and history access in offline zones without compromising server-side single-source-of-truth governance.

# **2.6 Related Systems and Existing Applications**

Several existing software utilities support technical calculations, property lookups, or field operations, though each exhibits architectural limitations when applied to integrated mechanical engineering field workflows:

* **Standalone Steam and Refrigerant Table Applications:** Mobile utilities such as IAPWS-IF97 Steam Tables allow engineers to look up thermodynamic properties on smartphones. However, these applications typically operate as isolated single-domain lookup tools without cloud-hosted relational database updates, multi-module bidirectional equation solvers, or automated parameter injection into algebraic formulas.  
* **The Engineering ToolBox:** The Engineering ToolBox is an online repository offering mechanical engineering reference tables and browser-based calculators. Despite its broad coverage, it is designed primarily for desktop web browsers rather than native Android mobile workflows, requires active internet connectivity for every page view, and separates static lookup tables from interactive solvers.  
* **WolframAlpha:** Powered by cloud-based symbolic computation, WolframAlpha evaluates general mathematical and engineering expressions on demand. However, it functions as a general-purpose computational engine rather than a specialized mechanical field tool, lacks curated industry-standard relational lookup tables tailored to field operations, and gates extended features behind paid subscriptions.  
* **Conventional Engineering Calculators (e.g., MechaniCalc):** Existing engineering calculator tools provide closed-form equation solvers for specific mechanical topics such as stress or fluid flow. However, most operate without a centralized cloud-hosted PostgreSQL database, automated bounded 1D linear interpolation, or integrated relational parameter injection.  
* **Cloud-Based Field Operations Platforms (Fieldwire and SafetyCulture):** Commercial platforms such as Fieldwire and SafetyCulture utilize cloud architectures to support industrial field teams. However, these platforms focus on task management, checklists, and safety documentation rather than deterministic mechanical engineering computations, mixed SI/Imperial unit normalization, or thermodynamic table lookups.

## **Comparative Feature Analysis**

| System / Feature | Cloud-Hosted Relational DB | Automated Bounded 1D Interpolation | Multi-Module Bidirectional Solver | Native Android \+ Local Read-Only Cache |
| :---- | :---- | :---- | :---- | :---- |
| **Standalone Steam Apps** | No | Single-domain only | No | Offline-only (No cloud sync) |
| **The Engineering ToolBox** | Web-based | No (Static tables) | No (Separate tools) | No (Browser-based) |
| **WolframAlpha** | Cloud-based | General symbolic math | General symbolic | No (Requires constant online) |
| **Fieldwire / SafetyCulture** | Cloud-based | No | No | Yes (General field tasks) |
| **EngiCalc (Proposed)** | **Yes (PostgreSQL)** | **Yes (Bounded P–T)** | **Yes (5 Core Modules)** | **Yes (Kotlin \+ Room Cache)** |

# **2.7 Synthesis and Research Gap**

Reviewed literature and existing utilities confirm that digital solvers and mobile reference tools reduce manual calculation delays and human transcription errors in mechanical engineering. Nevertheless, existing applications remain fragmented:

1. Standalone mobile thermodynamic apps are restricted to single-domain lookups without multi-module bidirectional closed-form solvers.  
2. Web-based reference repositories are poorly suited for native mobile ergonomics and become inaccessible during intermittent field connectivity.  
3. General-purpose cloud tools lack curated mechanical engineering reference datasets, automated relational parameter injection, and bounded 1D interpolation guardrails.

**The Research Gap:** There is currently no unified mobile computation and reference system tailored for field mechanical engineers that combines:

* A centralized cloud-hosted PostgreSQL relational database storing seven curated industry reference datasets;  
* A stateless server-side deterministic TypeScript computation engine supporting mixed SI/Imperial unit normalization, relational parameter injection, bidirectional closed-form solving, and bounded 1D linear interpolation;  
* RESTful API communication enforcing a single source of truth; and  
* A native Android (Kotlin) client with on-device local caching for read-only offline reference and recent calculation access.

EngiCalc directly addresses this gap.

# **2.8 Conceptual Framework**

The conceptual framework of the study adopts the Input–Process–Output (IPO) model to illustrate how user inputs and curated engineering datasets flow across the client-server architecture to generate verified engineering outputs.

## **INPUT**

* Google OAuth 2.0 Authentication Credentials  
* Calculation Module & Sub-Formula Selection (5 Closed-Form Modules)  
* Known Engineering Parameters with Mixed SI / Imperial Units  
* Bounded Saturated Steam & Refrigerant P–T Lookup Queries  
* Curated Industry Reference Datasets (7 Normalized PostgreSQL Tables)  
* Published ASME / ASHRAE Engineering Benchmarks & ISO/IEC 25010 Metrics

## **PROCESS**

1. **Native Android Client (Kotlin \+ Jetpack Compose)**  
   * Input Validation, Unit Selection, & Unknown Variable Targeting  
   * Connectivity State Detection (Online Live Execution vs. Offline Read-Only Mode)  
   * On-Device Local Cache (Room/SQLite: Cached Reference Tables & Latest 20 Local Logs)  
2. **Secure HTTPS / RESTful JSON API Layer** (Supabase Auth & Edge Routing)  
3. **Stateless Cloud Backend (Supabase)**  
   * TypeScript Deterministic Computation Engine: Mixed SI/Imperial Unit Normalization, Relational Parameter Injection, Bounded 1D Linear Interpolation, and Bidirectional Variable Solving  
   * PostgreSQL Relational Database: 7 Curated Mechanical Reference Datasets (Single Source of Truth)

## **OUTPUT**

* Verified Engineering Calculation Results (Requested Output Unit & Canonical SI)  
* Bounded 1D Interpolated Steam & Refrigerant P–T Properties with Bounding Row Trace  
* Searchable Curated Mechanical Reference Tables (7 Industry Datasets)  
* Read-Only Offline Access to Cached Reference Tables & Latest 20 Local Calculation Results  
* Validated Numerical Accuracy Benchmarks (Compared Against ASME / ASHRAE Standards)  
* ISO/IEC 25010 Software Quality Evaluation Ratings

## **Framework Narrative**

As illustrated in the IPO framework, the Input phase comprises user authentication via Google OAuth 2.0, selection of one of the five closed-form calculation modules (and explicit sub-formula where applicable), entry of known parameters in either SI or Imperial units, bounded P–T lookup queries, the seven curated reference datasets, published ASME/ASHRAE reference benchmarks, and ISO/IEC 25010 evaluation criteria. During the Process phase, the native Android client validates inputs, checks network availability, and communicates over HTTPS/RESTful JSON APIs with the stateless Supabase backend, where the centralized TypeScript computation engine performs unit normalization, relational table parameter injection, bounded 1D linear interpolation, and bidirectional algebraic solving against the normalized PostgreSQL database. Finally, the Output phase delivers verified calculation results, interpolated thermodynamic properties, locally cached reference tables and up to 20 device-local calculation results for read-only offline access, and numerical accuracy and software quality validation findings.

---

# **References**

* Al-Emran, M., Elsherif, H. M., & Shaalan, K. (2016). Investigating attitudes towards the use of mobile learning in higher education. *Computers in Human Behavior*, 56, 93–102. [https\://doi.org/10.1016/j.chb.2015.11.033](https://doi.org/10.1016/j.chb.2015.11.033)  
* American Society of Heating, Refrigerating and Air-Conditioning Engineers. (2021). *ASHRAE handbook—Fundamentals* (SI ed.). ASHRAE.  
* American Society of Mechanical Engineers. (2019). *ASME steam tables: Thermodynamic and transport properties of steam* (4th ed.). ASME Press.  
* Armbrust, M., Fox, A., Griffith, R., Joseph, A. D., Katz, R., Konwinski, A., Lee, G., Patterson, D., Rabkin, A., Stoica, I., & Zaharia, M. (2010). A view of cloud computing. *Communications of the ACM*, 53(4), 50–58. [https\://doi.org/10.1145/1721654.1721672](https://doi.org/10.1145/1721654.1721672)  
* Çengel, Y. A., & Boles, M. A. (2019). *Thermodynamics: An engineering approach* (9th ed.). McGraw-Hill Education.  
* Dinh, H. T., Lee, C., Niyato, D., & Wang, P. (2013). A survey of mobile cloud computing: Architecture, applications, and approaches. *Wireless Communications and Mobile Computing*, 13(18), 1587–1611. [https\://doi.org/10.1002/wcm.1203](https://doi.org/10.1002/wcm.1203)  
* Incropera, F. P., DeWitt, D. P., Bergman, T. L., & Lavine, A. S. (2017). *Principles of heat and mass transfer* (8th ed.). John Wiley & Sons.  
* International Organization for Standardization. (2011). *Systems and software engineering — Systems and software Quality Requirements and Evaluation (SQuaRE) — System and software quality models* (ISO/IEC Standard No. 25010:2011). [https\://www\.iso.org/standard/35733.html](https://www.iso.org/standard/35733.html)  
* Kim, J., Park, S., & Lee, H. (2020). Mobile field management systems for improving construction and plant engineering efficiency. *Automation in Construction*, 118, 103274\.  
* Lee, S., Yu, J., & Jeong, D. (2017). BIM acceptance model in construction organizations. *Journal of Management in Engineering*, 31(3), 04014048\. [https\://doi.org/10.1061/(ASCE)ME.1943-5479.0000252](https://doi.org/10.1061/\(ASCE\)ME.1943-5479.0000252)  
* Mell, P., & Grance, T. (2011). *The NIST definition of cloud computing* (NIST Special Publication 800-145). National Institute of Standards and Technology. [https\://doi.org/10.6028/NIST.SP.800-145](https://doi.org/10.6028/NIST.SP.800-145)  
* Moran, M. J., Shapiro, H. N., Boettner, D. D., & Bailey, M. B. (2018). *Fundamentals of engineering thermodynamics* (9th ed.). John Wiley & Sons.  
* Philippine Society of Mechanical Engineers. (2012). *Philippine mechanical engineering code*. PSME.

