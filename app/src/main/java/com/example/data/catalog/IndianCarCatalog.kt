package com.example.data.catalog

import com.example.data.model.CheckStatus
import com.example.data.model.ChecklistTemplate
import com.example.data.model.ChecklistTemplateItem
import com.example.data.model.CheckpointItem
import com.example.data.model.SyncStatus

data class CarBrandCatalogEntry(
    val brand: String,
    val models: List<String>
)

data class ChecklistTemplateEntry(
    val key: String,
    val category: String,
    val title: String,
    val guidance: String
)

object IndianCarCatalog {
    val brands: List<CarBrandCatalogEntry> = listOf(
        CarBrandCatalogEntry(
            brand = "Maruti Suzuki",
            models = listOf(
                "Swift", "Baleno", "Brezza", "Fronx", "Grand Vitara", "Ertiga",
                "Dzire", "Wagon R", "Alto K10", "Celerio", "Ignis", "XL6",
                "Ciaz", "Jimny", "S-Presso", "Eeco", "Invicto", "e Vitara"
            )
        ),
        CarBrandCatalogEntry(
            brand = "Hyundai",
            models = listOf(
                "Creta", "Venue", "i20", "Grand i10 Nios", "Exter", "Verna",
                "Alcazar", "Aura", "Tucson", "Creta Electric", "Ioniq 5", "Santro"
            )
        ),
        CarBrandCatalogEntry(
            brand = "Tata Motors",
            models = listOf(
                "Nexon", "Punch", "Harrier", "Safari", "Altroz", "Tiago",
                "Tigor", "Curvv", "Nexon EV", "Punch EV", "Tiago EV", "Curvv EV", "Sierra"
            )
        ),
        CarBrandCatalogEntry(
            brand = "Mahindra",
            models = listOf(
                "XUV700", "Scorpio-N", "Scorpio Classic", "Thar", "Thar Roxx",
                "XUV 3XO", "Bolero", "Bolero Neo", "XUV400 EV", "BE 6", "XEV 9e", "Marazzo"
            )
        ),
        CarBrandCatalogEntry(
            brand = "Kia",
            models = listOf("Seltos", "Sonet", "Carens", "Syros", "Carnival", "EV6", "EV9")
        ),
        CarBrandCatalogEntry(
            brand = "Toyota",
            models = listOf(
                "Innova Hycross", "Innova Crysta", "Fortuner", "Urban Cruiser Hyryder",
                "Glanza", "Urban Cruiser Taisor", "Rumion", "Hilux", "Camry", "Vellfire"
            )
        ),
        CarBrandCatalogEntry(
            brand = "Honda",
            models = listOf("City", "Elevate", "Amaze", "City e:HEV", "WR-V", "Jazz")
        ),
        CarBrandCatalogEntry(
            brand = "MG Motor",
            models = listOf("Hector", "Hector Plus", "Astor", "Windsor EV", "ZS EV", "Comet EV", "Gloster")
        ),
        CarBrandCatalogEntry(
            brand = "Skoda",
            models = listOf("Kushaq", "Slavia", "Kylaq", "Kodiaq", "Superb", "Octavia")
        ),
        CarBrandCatalogEntry(
            brand = "Volkswagen",
            models = listOf("Taigun", "Virtus", "Tiguan", "Polo", "Vento")
        ),
        CarBrandCatalogEntry(
            brand = "Renault",
            models = listOf("Kiger", "Triber", "Kwid", "Duster")
        ),
        CarBrandCatalogEntry(
            brand = "Nissan",
            models = listOf("Magnite", "X-Trail", "Kicks")
        ),
        CarBrandCatalogEntry(
            brand = "Jeep",
            models = listOf("Compass", "Meridian", "Wrangler", "Grand Cherokee")
        ),
        CarBrandCatalogEntry(
            brand = "Citroen",
            models = listOf("C3", "Aircross", "Basalt", "eC3", "C5 Aircross")
        ),
        CarBrandCatalogEntry(
            brand = "Force Motors",
            models = listOf("Gurkha 3-Door", "Gurkha 5-Door", "Urbania")
        ),
        CarBrandCatalogEntry(
            brand = "BYD",
            models = listOf("Atto 3", "Seal", "eMAX 7", "Sealion 7")
        ),
        CarBrandCatalogEntry(
            brand = "BMW",
            models = listOf("3 Series Gran Limousine", "X1", "X3", "X5", "2 Series", "5 Series", "iX1")
        ),
        CarBrandCatalogEntry(
            brand = "Mercedes-Benz",
            models = listOf("C-Class", "E-Class", "GLA", "GLC", "GLE", "A-Class Limousine", "EQB")
        ),
        CarBrandCatalogEntry(
            brand = "Audi",
            models = listOf("A4", "A6", "Q3", "Q5", "Q7", "Q8 e-tron")
        ),
        CarBrandCatalogEntry(
            brand = "Volvo",
            models = listOf("XC40 Recharge", "XC60", "XC90", "EX30", "S90")
        ),
        CarBrandCatalogEntry(
            brand = "Other / Custom",
            models = listOf("Custom Model")
        )
    )

    val fuelTypes: List<String> = listOf(
        "Petrol", "Diesel", "CNG", "Petrol + CNG", "Hybrid", "Electric (EV)"
    )

    val transmissions: List<String> = listOf(
        "Manual", "AMT", "CVT", "DCT / DSG", "Torque Converter", "iMT", "Single-Speed EV"
    )

    val ownershipOptionsNew: List<String> = listOf(
        "Brand New (Showroom Stock)", "Transit Yard Stock", "Demo Vehicle"
    )

    val ownershipOptionsPreOwned: List<String> = listOf(
        "1st Owner", "2nd Owner", "3rd Owner", "4th+ Owner", "Company / Fleet Registered"
    )

    val commonColors: List<String> = listOf(
        "White", "Silver", "Grey", "Black", "Blue", "Red", "Brown", "Green", "Beige / Gold", "Dual-Tone"
    )

    val majorCities: List<String> = listOf(
        "Bengaluru", "Mumbai", "Delhi NCR", "Hyderabad", "Pune", "Chennai",
        "Kolkata", "Ahmedabad", "Jaipur", "Chandigarh", "Kochi", "Lucknow", "Indore", "Surat"
    )

    val carBodyTypes: List<String> = listOf(
        "Hatchback",
        "Sedan",
        "SUV / Crossover",
        "MPV / 7-Seater",
        "Electric (EV)",
        "Luxury",
        "General"
    )

    fun modelsForBrand(brand: String): List<String> {
        return brands.firstOrNull { it.brand.equals(brand, ignoreCase = true) }?.models
            ?: listOf("Custom Model")
    }
}

object PdiChecklistTemplate {
    const val CAT_EXTERIOR = "Exterior & Body"
    const val CAT_ENGINE = "Engine & Mechanicals"
    const val CAT_INTERIOR = "Interior & Cabin"
    const val CAT_TYRES = "Tyres & Brakes"
    const val CAT_ROAD_TEST = "Suspension & Drive"
    const val CAT_ELECTRICAL = "Electricals & Safety"
    const val CAT_DOCUMENTS = "Documents & Legal"

    val categories: List<String> = listOf(
        CAT_EXTERIOR,
        CAT_ENGINE,
        CAT_INTERIOR,
        CAT_TYRES,
        CAT_ROAD_TEST,
        CAT_ELECTRICAL,
        CAT_DOCUMENTS
    )

    val entries: List<ChecklistTemplateEntry> = listOf(
        // 1. Exterior & Body
        ChecklistTemplateEntry("ext_front_bumper", CAT_EXTERIOR, "Front Bumper & Grille", "Check scratches, cracks, misalignment, tow-hook cap"),
        ChecklistTemplateEntry("ext_bonnet_hood", CAT_EXTERIOR, "Bonnet / Hood & Hinges", "Inspect paint uniformity, bolt tampering, dents"),
        ChecklistTemplateEntry("ext_windshield", CAT_EXTERIOR, "Front & Rear Windshield", "Check stone chips, cracks, manufacturing date stamp"),
        ChecklistTemplateEntry("ext_doors_left", CAT_EXTERIOR, "Left Doors, Fender & Quarter", "Inspect panel gaps, dings, repaint marks, rubber beading"),
        ChecklistTemplateEntry("ext_doors_right", CAT_EXTERIOR, "Right Doors, Fender & Quarter", "Inspect panel gaps, dings, repaint marks, door handles"),
        ChecklistTemplateEntry("ext_roof_pillars", CAT_EXTERIOR, "Roof Panel & A/B/C Pillars", "Verify original spot welds, zero structural repair"),
        ChecklistTemplateEntry("ext_rear_boot", CAT_EXTERIOR, "Rear Bumper, Tailgate & Boot", "Check boot floor seam sealant, spare wheel well rust"),
        ChecklistTemplateEntry("ext_lights_mirrors", CAT_EXTERIOR, "Headlamps, Taillamps & ORVMs", "Inspect moisture condensation, cracks, autofold mirrors"),

        // 2. Engine & Mechanicals
        ChecklistTemplateEntry("eng_oil_level", CAT_ENGINE, "Engine Oil Level & Quality", "Check dipstick level, sludge, milky emulsification"),
        ChecklistTemplateEntry("eng_coolant_brake", CAT_ENGINE, "Coolant & Brake Fluid", "Verify coolant color/level, reservoir stains, leaks"),
        ChecklistTemplateEntry("eng_battery", CAT_ENGINE, "Battery Voltage & Terminals", "Check corrosion, manufacturing date, cranking strength"),
        ChecklistTemplateEntry("eng_idle_nvh", CAT_ENGINE, "Engine Idle Sound & Blow-by", "Listen for knocking, tappet noise, dipstick blow-by"),
        ChecklistTemplateEntry("eng_underbody", CAT_ENGINE, "Underbody, Sump & Rust", "Inspect oil leaks, scraped sump guard, exhaust rust"),
        ChecklistTemplateEntry("eng_exhaust", CAT_ENGINE, "Exhaust Smoke & Emissions", "Check for white/blue/black smoke on revving"),

        // 3. Interior & Cabin
        ChecklistTemplateEntry("int_seats_trim", CAT_INTERIOR, "Seats, Upholstery & Carpets", "Check tears, stains, seat adjustment rails, dampness"),
        ChecklistTemplateEntry("int_dashboard", CAT_INTERIOR, "Dashboard, Steering & Controls", "Inspect scratches, steering wear vs odometer"),
        ChecklistTemplateEntry("int_ac_cooling", CAT_INTERIOR, "AC Cooling, Heater & Blower", "Verify vent temperature, compressor cut-off, odor"),
        ChecklistTemplateEntry("int_infotainment", CAT_INTERIOR, "Infotainment, Bluetooth & Audio", "Test touchscreen, CarPlay/Android Auto, all speakers"),
        ChecklistTemplateEntry("int_cluster", CAT_INTERIOR, "Instrument Cluster & Tell-tales", "Ensure check-engine, ABS, airbag lights clear post-start"),
        ChecklistTemplateEntry("int_windows_locks", CAT_INTERIOR, "Power Windows, Locks & Sunroof", "Test anti-pinch, child lock, sunroof drainage/seals"),

        // 4. Tyres & Brakes
        ChecklistTemplateEntry("tyre_fl", CAT_TYRES, "Front Left Tyre & Wheel", "Check tread depth (mm), MFD week/year, sidewall bulge"),
        ChecklistTemplateEntry("tyre_fr", CAT_TYRES, "Front Right Tyre & Wheel", "Check tread depth (mm), uneven wear, alloy rash"),
        ChecklistTemplateEntry("tyre_rl", CAT_TYRES, "Rear Left Tyre & Wheel", "Check tread depth (mm), MFD match, valve cap"),
        ChecklistTemplateEntry("tyre_rr", CAT_TYRES, "Rear Right Tyre & Wheel", "Check tread depth (mm), punctures, lug nuts"),
        ChecklistTemplateEntry("tyre_spare_tools", CAT_TYRES, "Spare Wheel, Jack & Tool Kit", "Confirm spare tyre pressure, jack, spanner, warning triangle"),
        ChecklistTemplateEntry("tyre_brakes", CAT_TYRES, "Brake Pads, Discs & Handbrake", "Inspect disc lip wear, pad thickness, parking brake hold"),

        // 5. Suspension & Drive
        ChecklistTemplateEntry("drv_clutch_gear", CAT_ROAD_TEST, "Clutch / Gearbox Shifting", "Test smooth shifts across all gears, reverse engage"),
        ChecklistTemplateEntry("drv_steering", CAT_ROAD_TEST, "Steering Alignment & Play", "Check straight-line tracking, steering return, vibrations"),
        ChecklistTemplateEntry("drv_suspension", CAT_ROAD_TEST, "Suspension Noise & Ride", "Check thuds over speed breakers, strut oil leakage"),
        ChecklistTemplateEntry("drv_braking", CAT_ROAD_TEST, "Braking Bite & ABS Response", "Test straight-line braking, pedal vibration, ABS kick"),
        ChecklistTemplateEntry("drv_pickup", CAT_ROAD_TEST, "Pickup, Turbo & NVH", "Verify smooth acceleration, zero misfire or bearing hum"),

        // 6. Electricals & Safety
        ChecklistTemplateEntry("elec_airbags", CAT_ELECTRICAL, "Airbags, Seatbelts & ISOFIX", "Inspect belt retraction, pretensioners, airbag covers"),
        ChecklistTemplateEntry("elec_wipers_horn", CAT_ELECTRICAL, "Wipers, Washers & Horn", "Test blade condition, washer jets, dual-tone horn"),
        ChecklistTemplateEntry("elec_camera_sensors", CAT_ELECTRICAL, "Reverse Camera & Parking Sensors", "Verify feed clarity, guidelines, buzzer beep"),
        ChecklistTemplateEntry("elec_keys_remote", CAT_ELECTRICAL, "Both Key Fobs & Immobilizer", "Confirm 2 working keys, keyless entry, push-button start"),
        ChecklistTemplateEntry("elec_obd_scan", CAT_ELECTRICAL, "OBD-II Diagnostic / Fault Codes", "Scan ECU/ABS/Airbag DTCs & verify real odometer"),

        // 7. Documents & Legal (India)
        ChecklistTemplateEntry("doc_rc_form21", CAT_DOCUMENTS, "RC / Form 21 Sales Certificate", "Verify owner details, RTO code, fitness validity"),
        ChecklistTemplateEntry("doc_vin_match", CAT_DOCUMENTS, "VIN / Chassis & Engine No. Match", "Match stamped chassis plate against invoice/RC"),
        ChecklistTemplateEntry("doc_insurance", CAT_DOCUMENTS, "Insurance Policy & NCB Status", "Check Zero-Dep/Comprehensive validity & claim history"),
        ChecklistTemplateEntry("doc_puc_fastag", CAT_DOCUMENTS, "PUC, FASTag & Challan Check", "Verify valid PUC, active FASTag, pending e-challans"),
        ChecklistTemplateEntry("doc_service_noc", CAT_DOCUMENTS, "Service Book, Warranty & NOC", "Verify service stamps, hypothecation/Form 35 if financed")
    )

    fun createDefaultCheckpoints(): List<CheckpointItem> {
        return entries.map { entry ->
            CheckpointItem(
                key = entry.key,
                category = entry.category,
                title = entry.title,
                guidance = entry.guidance,
                status = CheckStatus.PENDING,
                remark = "",
                photos = emptyList()
            )
        }
    }

    const val DEFAULT_STANDARD_TEMPLATE_ID = "tpl_builtin_standard"

    val builtInTemplates: List<ChecklistTemplate> by lazy {
        val allStandardItems = entries.map {
            ChecklistTemplateItem(it.key, it.category, it.title, it.guidance)
        }

        val hatchbackExcludedKeys = setOf("elec_obd_scan", "drv_pickup")
        val hatchbackItems = allStandardItems.filterNot { it.key in hatchbackExcludedKeys }

        val sedanExtraItems = listOf(
            ChecklistTemplateItem(
                key = "sedan_boot_hydraulic",
                category = CAT_EXTERIOR,
                title = "Boot Lid Struts & Trunk Carpet",
                guidance = "Check boot hinge alignment, rear parcel shelf, water ingress in trunk"
            ),
            ChecklistTemplateItem(
                key = "sedan_rear_comfort",
                category = CAT_INTERIOR,
                title = "Rear Armrest, AC Vents & Sunblind",
                guidance = "Inspect rear blower flow, cupholders, charging ports, rear sunshade"
            )
        )

        val suvExtraItems = listOf(
            ChecklistTemplateItem(
                key = "suv_awd_4x4",
                category = CAT_ROAD_TEST,
                title = "4x4 / AWD Transfer Case & Drive Modes",
                guidance = "Test 4H/4L engagement, terrain modes, hill descent control, differential noise"
            ),
            ChecklistTemplateItem(
                key = "suv_skid_underbody",
                category = CAT_ENGINE,
                title = "Skid Plates, Side Steps & Cladding",
                guidance = "Check front/rear bash plates, wheel arch cladding, footstep mounts"
            ),
            ChecklistTemplateItem(
                key = "suv_roof_sunroof",
                category = CAT_EXTERIOR,
                title = "Roof Rails & Panoramic Sunroof Drains",
                guidance = "Check panoramic glass operation, curtain motor, drain channel blockages"
            ),
            ChecklistTemplateItem(
                key = "suv_third_row_ac",
                category = CAT_INTERIOR,
                title = "3rd-Row Folding Seats & Rear AC Vents",
                guidance = "Verify seat tumble/fold latches, roof/pillar AC vents, rear USB ports"
            )
        )

        val evExcludedKeys = setOf("eng_oil_level", "eng_idle_nvh", "eng_exhaust", "drv_clutch_gear", "doc_puc_fastag")
        val evExtraItems = listOf(
            ChecklistTemplateItem(
                key = "ev_hv_battery_soh",
                category = CAT_ENGINE,
                title = "HV Battery SoH & Range Estimate",
                guidance = "Verify state-of-health %, cell balance readout, no HV battery warning lights"
            ),
            ChecklistTemplateItem(
                key = "ev_charging_port",
                category = CAT_ELECTRICAL,
                title = "CCS2 Fast-Charge & AC Port Flap",
                guidance = "Check port pins, locking actuator, dust cap, AC & DC charging handshakes"
            ),
            ChecklistTemplateItem(
                key = "ev_portable_charger",
                category = CAT_TYRES,
                title = "Portable 15A Charger & Wallbox Kit",
                guidance = "Confirm OEM charging brick, undamaged cables, carry bag & earthing adapter"
            ),
            ChecklistTemplateItem(
                key = "ev_regen_motor_nvh",
                category = CAT_ROAD_TEST,
                title = "Regenerative Braking & Motor NVH",
                guidance = "Test all regen levels/paddles, creep mode, silent motor acceleration"
            ),
            ChecklistTemplateItem(
                key = "ev_thermal_undertray",
                category = CAT_ENGINE,
                title = "Battery Pack Undertray & Thermal Coolant",
                guidance = "Inspect bottom battery armor plate for scrapes/dents, verify battery coolant level"
            )
        )

        listOf(
            ChecklistTemplate(
                id = DEFAULT_STANDARD_TEMPLATE_ID,
                name = "Standard 41-Point PDI",
                carType = "General",
                description = "Complete Cars24-style Indian new & pre-owned car PDI across all 7 categories.",
                items = allStandardItems,
                isBuiltIn = true,
                syncStatus = SyncStatus.SYNCED
            ),
            ChecklistTemplate(
                id = "tpl_builtin_hatchback",
                name = "Hatchback / City Car PDI",
                carType = "Hatchback",
                description = "Streamlined inspection for Indian hatchbacks (Swift, Baleno, i20, Altroz, Punch).",
                items = hatchbackItems,
                isBuiltIn = true,
                syncStatus = SyncStatus.SYNCED
            ),
            ChecklistTemplate(
                id = "tpl_builtin_sedan",
                name = "Sedan / Executive PDI",
                carType = "Sedan",
                description = "Includes sedan boot struts, rear executive seating, and highway NVH checks.",
                items = allStandardItems + sedanExtraItems,
                isBuiltIn = true,
                syncStatus = SyncStatus.SYNCED
            ),
            ChecklistTemplate(
                id = "tpl_builtin_suv",
                name = "SUV / 4x4 Detailed PDI",
                carType = "SUV / Crossover",
                description = "Extended 45-point flow with 4x4/AWD, skid plates, panoramic roof, and 3rd-row checks.",
                items = allStandardItems + suvExtraItems,
                isBuiltIn = true,
                syncStatus = SyncStatus.SYNCED
            ),
            ChecklistTemplate(
                id = "tpl_builtin_ev",
                name = "Electric Vehicle (EV) PDI",
                carType = "Electric (EV)",
                description = "EV-specific checklist with HV battery SoH, CCS2 charging port, charger kit & regen modes.",
                items = allStandardItems.filterNot { it.key in evExcludedKeys } + evExtraItems,
                isBuiltIn = true,
                syncStatus = SyncStatus.SYNCED
            )
        )
    }
}
