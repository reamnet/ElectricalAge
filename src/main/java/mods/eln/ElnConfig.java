package mods.eln;

import mods.eln.nuclear.hazard.NuclearHazardSettings;
import net.neoforged.neoforge.common.ModConfigSpec;

/** EA's server-side balancing knobs (config/eln-synced.toml). The first: battery lifespan (Baughn 2026-10-17). */
public final class ElnConfig {
    private ElnConfig() {
    }

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue[] SOURCE_LAMP_HOURS = new ModConfigSpec.DoubleValue[6];
    private static final ModConfigSpec.BooleanValue[] SOURCE_LAMP_INFINITE = new ModConfigSpec.BooleanValue[6];
    static final ModConfigSpec.DoubleValue BATTERY_LIFE_FACTOR;
    static final ModConfigSpec.IntValue AUTOMINER_RANGE;
    static final ModConfigSpec.BooleanValue PROBE_DETAILS;
    static final ModConfigSpec.BooleanValue CONVERT_CABLES;
    static final ModConfigSpec.BooleanValue LINKS_FROZEN;
    private static final ModConfigSpec.BooleanValue CONTACT_ARC_EFFECTS, CONTACT_ARC_DAMAGE;
    private static final ModConfigSpec.BooleanValue BATTERY_VENT_EFFECTS;
    static final ModConfigSpec.BooleanValue WRECKS_REPAIRABLE;
    static final ModConfigSpec.DoubleValue CABLE_AIR_COST;
    static final ModConfigSpec.DoubleValue CABLE_REST_COST;
    static final ModConfigSpec.BooleanValue CABLE_RESTS;
    static final ModConfigSpec.BooleanValue INTROSPECT_REMOTE;
    static final ModConfigSpec.DoubleValue COAL_LAG, MIN_FIRE, COAL_KINDLE, OIL_LIGHT;
    static final ModConfigSpec.DoubleValue DEPTH_C, DEPTH_PER_BLOCK, NETHER_C, HEAT_FURNACE_FUEL;
    static final ModConfigSpec.DoubleValue BIKE_POWERED, BIKE_PEDALLING, BIKE_WINDOW, BIKE_MOTOR, BIKE_TIP_DELAY, BIKE_TIP_CHANCE,
        BIKE_CRASH, BIKE_JUMP, BIKE_STEP, BIKE_TURN, BIKE_TURN_TOP, BIKE_LAMP, TERRAIN_STEP, TERRAIN_JUMP, TERRAIN_MOTOR;
    static final ModConfigSpec.DoubleValue ANVIL_POWER, ANVIL_UNIT, ANVIL_NAME, ANVIL_RESUME, ANVIL_SAG, ANVIL_GAP, ANVIL_PLATEAU;
    static final ModConfigSpec.IntValue ANVIL_BURSTS;
    static final ModConfigSpec.DoubleValue BANK_FARADS, BANK_VOLTS, BANK_LEAK, POWER_CAP_LEAK;
    private static final ModConfigSpec.DoubleValue ROD_FORMER_JOULES;
    private static final ModConfigSpec.IntValue REACTOR_FUEL_DURATION;
    private static final ModConfigSpec.BooleanValue NUCLEAR_HAZARDS, NUCLEAR_FAILURE_MARKERS;
    private static final ModConfigSpec.BooleanValue NUCLEAR_SANDBOX, NUCLEAR_SANDBOX_BLAST;
    private static final ModConfigSpec.BooleanValue NUCLEAR_SANDBOX_DAMAGE, NUCLEAR_SANDBOX_INSTABILITY,
        NUCLEAR_SANDBOX_MELTDOWN, NUCLEAR_SANDBOX_HOUSING;
    private static final ModConfigSpec.IntValue NUCLEAR_SANDBOX_BLOCKS, NUCLEAR_SANDBOX_DEBRIS,
        NUCLEAR_SANDBOX_CONTAMINATION, NUCLEAR_SANDBOX_ENTITY_DAMAGE, NUCLEAR_SANDBOX_BLAST_RADIUS;
    private static final ModConfigSpec.IntValue NUCLEAR_SAMPLE_INTERVAL, NUCLEAR_POINT_CAP, NUCLEAR_RADIUS_CAP;
    static final ModConfigSpec.DoubleValue LAKE_SIZE, FULL_AT, SEEP_SHARE, STEAM_SHARE, STEAM_PER_BUCKET;

    public static double sourceLampHours(int technology) {return SPEC.isLoaded()?SOURCE_LAMP_HOURS[technology].get():new double[]{24,12,168,48,672,96}[technology];}
    public static boolean sourceLampInfinite(int technology) {return SPEC.isLoaded()&&SOURCE_LAMP_INFINITE[technology].get();}
    // Turbine blades (ForkPatch 1.21.1 items.turbineBlades.<tier>): a turbine's consumable; condition wears with the
    // fuel's temperature and corrosiveness (the turbine consumer is not ported yet). Iron + steel tiers ported 2026-11-18.
    private static final java.util.Map<String,ModConfigSpec.DoubleValue> TURBINE_BLADE_LIFE_HOURS = new java.util.HashMap<>();
    private static final java.util.Map<String,ModConfigSpec.BooleanValue> TURBINE_BLADE_INFINITE = new java.util.HashMap<>();
    private static final java.util.Map<String,Double> TURBINE_BLADE_DEFAULT_HOURS = new java.util.HashMap<>();

    public static double turbineBladeLifeHours(String tier) {return SPEC.isLoaded()?TURBINE_BLADE_LIFE_HOURS.get(tier).get():TURBINE_BLADE_DEFAULT_HOURS.get(tier);}
    public static boolean turbineBladeInfiniteLife(String tier) {return SPEC.isLoaded()&&TURBINE_BLADE_INFINITE.get(tier).get();}

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("balancing");
        BATTERY_LIFE_FACTOR = b.comment("Battery lifespan multiplier: wear is divided by this value. Wear also doubles",
                "every 10 °C above 30 °C and rises up to 4x as charge runs low.")
            .defineInRange("batteryLifeFactor", 25.0, 0.01, 10000.0);
        HEAT_FURNACE_FUEL = b.comment("Fuel heat output multiplier in the Stone and Fuel Heat Furnaces.")
            .defineInRange("heatFurnaceFuelFactor", 2.5, 0.01, 100.0);
        AUTOMINER_RANGE = b.comment("Auto Miner ore search radius in blocks around its shaft once at depth.")
            .defineInRange("autominerRange", 24, 1, 64);
        b.pop();
        b.push("electricalHazards");
        CONTACT_ARC_EFFECTS = b.comment("Show fictional sparks and flashes when supported contacts interrupt current.")
            .define("contactArcEffects", false);
        CONTACT_ARC_DAMAGE = b.comment("Let configured contact flashes affect nearby living entities.")
            .define("contactArcDamage", false);
        BATTERY_VENT_EFFECTS = b.comment("Show a brief cloud and hiss when an advanced battery vents.")
            .define("batteryVentEffects", false);
        b.pop();
        b.push("fire");
        COAL_LAG = b.comment("Seconds a coal fire in a Stone Heat Furnace takes to spread through its fuel bed towards the air setting.")
            .defineInRange("coalLagSeconds", 180.0, 0.0, 3600.0);
        MIN_FIRE = b.comment("Minimum fraction of full power for an oil burner flame; asking for less extinguishes it.",
                "A coal fire with its air shut instead smoulders down to embers.")
            .defineInRange("minFire", 0.15, 0.0, 1.0);
        COAL_KINDLE = b.comment("Seconds to relight a cold coal fire in a Stone Heat Furnace.").defineInRange("coalKindleSeconds", 30.0, 0.0, 3600.0);
        OIL_LIGHT = b.comment("Seconds to light an oil burner in a Fuel Heat Furnace.").defineInRange("oilLightSeconds", 3.0, 0.0, 3600.0);
        b.pop();
        b.push("ambient");
        DEPTH_C = b.comment("Base underground ambient temperature (°C) before geothermal gradient.",
                "Surface biome temperatures blend into this between 4 and 32 blocks below the surface.")
            .defineInRange("depthC", 15.0, -50.0, 200.0);
        DEPTH_PER_BLOCK = b.comment("Geothermal gradient: ambient temperature increase (°C) per block below the surface.")
            .defineInRange("depthPerBlock", 0.1, 0.0, 10.0);
        NETHER_C = b.comment("Ambient temperature (°C) in ultra-warm dimensions where water evaporates (e.g. the Nether).")
            .defineInRange("netherC", 90.0, -50.0, 1000.0);
        b.pop();
        b.push("cables");
        CONVERT_CABLES = b.comment("Convert legacy cable blocks to voxel cables as chunks load.")
            .define("convertOnLoad", false);
        LINKS_FROZEN = b.comment("Links freeze: voxel cables connect only as their stored joints say; the contact rules run only for what is laid or",
                "placed, and write what they find as joints. Off: the rules find the links at every reconnect, as before.")
            .define("linksFrozen", true);
        CABLE_AIR_COST = b.comment("Cost of a cable voxel routed through the air, as a multiple of one lying on a support.",
                "Higher keeps routes on floors and walls longer; 1 makes the air as cheap as a support.")
            .defineInRange("cableAirCost", 1.4, 1.0, 10.0);
        CABLE_REST_COST = b.comment("Cost of a cable voxel resting on another cable or a pipe (cableRests), as a multiple of one on a block.",
                "Above 1, a route crosses over a cable but runs beside it rather than along its top; below cableAirCost, a pipe",
                "across a gap is still taken before the air.")
            .defineInRange("cableRestCost", 1.3, 1.0, 10.0);
        CABLE_RESTS = b.comment("Cables may rest on other cables and on pipes (flush on an even-sided one, else on a cream pad a voxel deep);",
                "taking a support away breaks what rests on it into kits. Off: cables lie only on blocks, as before.")
            .define("cableRests", false);
        b.pop();
        b.push("failure");
        WRECKS_REPAIRABLE = b.comment("A machine wrecked by its own explosion (a burst tank or boiler, a blown battery) can be rebuilt in place with",
                "one of the same machine. Off: a wreck only gives scrap when broken.")
            .define("wrecksRepairable", false);
        b.pop();
        b.push("bike");
        BIKE_POWERED = b.comment("Electric Bike top speed under battery power, in blocks per second (an average horse is ~9.5).")
            .defineInRange("poweredSpeed", 9.5, 0.5, 40.0);
        BIKE_PEDALLING = b.comment("Electric Bike top speed without battery charge (pedalling), in blocks per second (sprinting is 5.6).")
            .defineInRange("pedallingSpeed", 6.6, 0.5, 40.0);
        BIKE_WINDOW = b.comment("Electric Bike input smoothing window in seconds (higher values feel heavier and more bicycle-like).")
            .defineInRange("inputAverageSeconds", 2.5, 0.05, 10.0);
        BIKE_MOTOR = b.comment("Electric Bike motor power draw at full speed, in watts (scales with speed squared, capped by battery rating).")
            .defineInRange("motorWatts", 100.0, 0.0, 10000.0);
        BIKE_TIP_DELAY = b.comment("Seconds a stationary Electric Bike stays upright with a rider before it may tip over.")
            .defineInRange("tipOverDelaySeconds", 5.0, 0.0, 3600.0);
        BIKE_TIP_CHANCE = b.comment("Probability per second that a stationary Electric Bike tips over after tipOverDelaySeconds (0 disables).")
            .defineInRange("tipOverChancePerSecond", 0.1, 0.0, 1.0);
        BIKE_CRASH = b.comment("Speed loss (blocks per second) against a wall on the ground that throws the rider off an Electric Bike.")
            .defineInRange("crashSpeed", 3.0, 0.0, 100.0);
        BIKE_JUMP = b.comment("Electric Bike full-charge jump height, in blocks (1.31 clears one full block).")
            .defineInRange("jumpHeight", 1.31, 0.0, 5.0);
        BIKE_STEP = b.comment("Electric Bike step-up height without jumping, in blocks (0.63 climbs slabs and stairs; 1.0+ climbs full blocks).")
            .defineInRange("stepHeight", 0.63, 0.0, 2.0);
        BIKE_TURN = b.comment("Electric Bike steering turn rate at low speed, in degrees per tick.")
            .defineInRange("turnRate", 12.0, 0.5, 180.0);
        BIKE_TURN_TOP = b.comment("Electric Bike steering turn rate at powered top speed and above, in degrees per tick (interpolated from turnRate).")
            .defineInRange("turnRateAtTopSpeed", 5.0, 0.5, 180.0);
        BIKE_LAMP = b.comment("Front headlamp power draw from the trunk battery on Electric and Terrain Bikes, in watts.")
            .defineInRange("lampWatts", 20.0, 0.0, 1000.0);
        TERRAIN_STEP = b.comment("Terrain Bike step-up height without jumping, in blocks (1.13 climbs full blocks).")
            .defineInRange("terrainStepHeight", 1.13, 0.0, 2.0);
        TERRAIN_JUMP = b.comment("Terrain Bike full-charge jump height, in blocks.")
            .defineInRange("terrainJumpHeight", 2.5, 0.0, 6.0);
        TERRAIN_MOTOR = b.comment("Terrain Bike motor power draw at full speed, in watts.")
            .defineInRange("terrainMotorWatts", 150.0, 0.0, 10000.0);
        b.pop();
        b.push("anvil");
        ANVIL_POWER = b.comment("Electrical Anvil power draw while welding at 400 V, in watts.")
            .defineInRange("power", 5000.0, 10.0, 1e6);
        ANVIL_UNIT = b.comment("Electrical Anvil energy required per unit of repair material (one quarter of tool durability), in joules.")
            .defineInRange("joulesPerUnit", 40000.0, 0.0, 1e9);
        ANVIL_NAME = b.comment("Electrical Anvil energy required to engrave a new tool name, in joules.").defineInRange("joulesPerName", 2000.0, 0.0, 1e9);
        ANVIL_RESUME = b.comment("Electrical Anvil start voltage threshold as a fraction of 400 V to begin a welding pulse.").defineInRange("resumeFraction", 0.95, 0.0, 2.0);
        ANVIL_PLATEAU = b.comment("Electrical Anvil fallback start voltage threshold (fraction of 400 V) if supply voltage levels off for 2 s below resumeFraction.")
            .defineInRange("plateauFraction", 0.93, 0.0, 2.0);
        ANVIL_SAG = b.comment("Electrical Anvil voltage sag threshold (fraction of 400 V) below which a welding pulse pauses while keeping progress.").defineInRange("sagFraction", 0.9, 0.0, 2.0);
        ANVIL_BURSTS = b.comment("Number of welding bursts the Electrical Anvil splits each unit of repair material into.")
            .defineInRange("burstsPerUnit", 2, 1, 100);
        ANVIL_GAP = b.comment("Minimum recovery pause between Electrical Anvil welding bursts, in seconds.")
            .defineInRange("burstGapSeconds", 3.0, 0.0, 600.0);
        b.pop();
        b.push("capacitorBank");
        BANK_FARADS = b.comment("Capacitor Bank capacitance, in farads.")
            .defineInRange("capacitanceFarads", 1.44, 0.001, 100.0);
        BANK_VOLTS = b.comment("Capacitor Bank rated voltage, in volts (bursts above 1.3x this rating).").defineInRange("ratingVolts", 500.0, 1.0, 100000.0);
        BANK_LEAK = b.comment("Capacitor Bank self-discharge time constant (RC), in seconds.")
            .defineInRange("leakTauSeconds", 1800.0, 1.0, 1e9);
        POWER_CAP_LEAK = b.comment("Power Capacitor self-discharge time constant (RC), in seconds.")
            .defineInRange("powerCapacitorLeakTauSeconds", 1800.0, 1.0, 1e9);
        b.pop();
        b.push("oilLakes");
        LAKE_SIZE = b.comment("Volume multiplier for newly generated underground oil lakes (increases depth while keeping the same footprint).")
            .defineInRange("sizeMultiplier", 2.0, 0.25, 5.0);
        FULL_AT = b.comment("Oil lake fill fraction at or below which natural seepage reaches maximum; above this it falls linearly to zero when full.").defineInRange("seepFullAt", 0.25, 0.0, 1.0);
        SEEP_SHARE = b.comment("Maximum natural oil lake seepage rate, as a fraction of a 400 V (4 kW) Oil Pump's nominal rate (shared by all pumps on the lake).").defineInRange("seepMaxShare", 0.25, 0.0, 1.0);
        STEAM_SHARE = b.comment("Maximum steam-boosted oil lake seepage rate, as a fraction of a 400 V (4 kW) Oil Pump's nominal rate.").defineInRange("seepSteamShare", 1.0, 0.0, 10.0);
        STEAM_PER_BUCKET = b.comment("Mass of injected steam (kg) required to boost oil lake seepage by one bucket of crude.")
            .defineInRange("steamKgPerBucket", 0.2, 0.001, 100.0);
        b.pop();
        b.push("probe");
        PROBE_DETAILS = b.comment("Show full Jade probe details by default without needing to sneak or hold Jade's details key.")
            .define("details", false);
        b.pop();
        b.push("lighting");b.push("lamps");
        String[] technologies={"incandescent","carbon","fluorescent","farming","led","halogen"};
        double[] defaults={24,12,168,48,672,96};
        for(int i=0;i<technologies.length;i++){
            b.push(technologies[i]);
            SOURCE_LAMP_HOURS[i]=b.comment("Source-rated bulb nominal lifetime in real hours; existing used bulbs retain absolute remaining hours.").defineInRange("nominalLifeInHours",defaults[i],1.0,8760.0);
            SOURCE_LAMP_INFINITE[i]=b.comment("Disable wear for this source bulb technology.").define("infiniteLifeEnabled",false);
            b.pop();
        }
        b.pop();b.pop();
        // turbine blades (ForkPatch 1.21.1 items.turbineBlades.<tier>; source TurbineBladeDescriptor.kt BladeConfigData)
        b.push("items");b.push("turbineBlades");
        String[] bladeTiers={"iron","steel","alloy","tungsten"};
        double[] bladeDefaultHours={10.0,64.0,400.0,2000.0};
        for(int i=0;i<bladeTiers.length;i++){
            b.push(bladeTiers[i]);
            TURBINE_BLADE_DEFAULT_HOURS.put(bladeTiers[i],bladeDefaultHours[i]);
            TURBINE_BLADE_LIFE_HOURS.put(bladeTiers[i],b.comment("Nominal lifetime (real hours) of this turbine blade tier at mild, clean fuel conditions;","must stay above 0 (ForkPatch: cast iron ~10 h as an early-game throwaway).")
                .defineInRange("nominalLifeHours",bladeDefaultHours[i],0.001,87600.0));
            TURBINE_BLADE_INFINITE.put(bladeTiers[i],b.comment("Disable wear for this turbine blade tier.").define("infiniteLifeEnabled",false));
            b.pop();
        }
        b.pop();b.pop();

        b.push("nuclear");
        ROD_FORMER_JOULES = b.comment("Electrical Age joules for one fictional rod-forming operation.",
                "Changing this cost discards paid progress at the old cost.")
            .defineInRange("rodFormerJoules", mods.eln.nuclear.RodFormerWork.COST_JOULES, 1.0, 1e9);
        REACTOR_FUEL_DURATION = b.comment("Full-output game ticks per newly loaded fictional reactor fuel assembly.",
                "108000 ticks is 90 minutes at 20 TPS. Existing loaded assemblies keep their paid work.")
            .defineInRange("reactorFuelDurationTicks", mods.eln.nuclear.NuclearReactorWork.DEFAULT_FUEL_TICKS,
                1, mods.eln.nuclear.NuclearReactorWork.MAX_FUEL_TICKS);
        var hazards = NuclearHazardSettings.DEFAULT;
        b.push("hazards");
        NUCLEAR_HAZARDS = b.define("enabled", hazards.enabled());
        NUCLEAR_FAILURE_MARKERS = b.comment("Allow new fictional failure markers. Previously saved markers remain.")
            .define("failureMarkers", hazards.failureMarkers());
        NUCLEAR_SAMPLE_INTERVAL = b.defineInRange("intervalTicks", hazards.intervalTicks(),
            NuclearHazardSettings.INTERVAL_TICKS_MIN, NuclearHazardSettings.INTERVAL_TICKS_MAX);
        NUCLEAR_POINT_CAP = b.defineInRange("pointCap", hazards.pointCap(),
            NuclearHazardSettings.POINT_CAP_MIN, NuclearHazardSettings.POINT_CAP_MAX);
        NUCLEAR_RADIUS_CAP = b.defineInRange("radiusCap", hazards.radiusCap(),
            NuclearHazardSettings.RADIUS_CAP_MIN, NuclearHazardSettings.RADIUS_CAP_MAX);
        b.push("sandbox");
        NUCLEAR_SANDBOX = b.comment("With nuclear.hazards.enabled, offer Manual Sandbox gameplay.")
            .define("enabled", false);
        NUCLEAR_SANDBOX_DAMAGE = b.define("reactorDamage", false);
        NUCLEAR_SANDBOX_INSTABILITY = b.define("instability", false);
        NUCLEAR_SANDBOX_MELTDOWN = b.define("meltdown", false);
        NUCLEAR_SANDBOX_HOUSING = b.define("destroyHousing", false);
        NUCLEAR_SANDBOX_DEBRIS = b.defineInRange("debrisCount", 0, 0, 8);
        NUCLEAR_SANDBOX_CONTAMINATION = b.comment("Lifetime in game ticks for a local fictional marker. Zero disables it.")
            .defineInRange("contaminationTicks", 0, 0, 12000);
        NUCLEAR_SANDBOX_ENTITY_DAMAGE = b.defineInRange("entityDamage", 0, 0, 8);
        NUCLEAR_SANDBOX_BLAST = b.comment("Enable a cosmetic blast on meltdown. Entity damage is configured separately. No fire or knockback.")
            .define("blastEffects", false);
        NUCLEAR_SANDBOX_BLAST_RADIUS = b.comment("Visual radius of the Minecraft explosion, in blocks.")
            .defineInRange("blastVisualRadius", 3, 1, 4);
        NUCLEAR_SANDBOX_BLOCKS = b.comment("Maximum nearby tagged decoration blocks removed, without drops, per meltdown.")
            .defineInRange("blockDamageLimit", 0, 0, mods.eln.nuclear.hazard.NuclearSandbox.MAX_BLOCKS);
        b.pop();
        b.pop();
        b.pop();

        b.push("introspect");
        INTROSPECT_REMOTE = b.comment("Allow operator clients to query live device introspection reports over the network (/eln describe works for ops either way).")
            .define("remote", false);
        b.pop();
        SPEC = b.build();
    }

    public static boolean contactArcEffects() { return SPEC.isLoaded() && CONTACT_ARC_EFFECTS.get(); }
    public static boolean contactArcDamage() { return SPEC.isLoaded() && CONTACT_ARC_DAMAGE.get(); }
    public static boolean batteryVentEffects() { return SPEC.isLoaded() && BATTERY_VENT_EFFECTS.get(); }

    /** Cached (the battery processes read it every second). */
    public static volatile double batteryLifeFactor = 25.0;
    public static volatile double heatFurnaceFuelFactor = 2.5;
    /** Whether Jade shows detail lines without sneaking (config probe.details). */
    public static volatile boolean probeDetails = false;
    /** The six-node Power Capacitor's leak, RC (s): config capacitorBank.powerCapacitorLeakTauSeconds. */
    public static volatile double powerCapacitorLeakTauS = 1800;

    public static double rodFormerJoules() {
        return SPEC.isLoaded() ? ROD_FORMER_JOULES.get() : mods.eln.nuclear.RodFormerWork.COST_JOULES;
    }

    public static int reactorFuelDurationTicks() {
        return SPEC.isLoaded() ? REACTOR_FUEL_DURATION.get() : mods.eln.nuclear.NuclearReactorWork.DEFAULT_FUEL_TICKS;
    }

    public static NuclearHazardSettings nuclearHazards() {
        if (!SPEC.isLoaded()) return NuclearHazardSettings.DEFAULT;
        return new NuclearHazardSettings(NUCLEAR_HAZARDS.get(), NUCLEAR_FAILURE_MARKERS.get(),
            NUCLEAR_SAMPLE_INTERVAL.get(), NUCLEAR_POINT_CAP.get(), NUCLEAR_RADIUS_CAP.get());
    }

    public static boolean nuclearSandbox() {
        return SPEC.isLoaded() && NUCLEAR_HAZARDS.get() && NUCLEAR_SANDBOX.get();
    }

    public static boolean nuclearSandboxBlast() { return nuclearSandbox() && NUCLEAR_SANDBOX_BLAST.get(); }
    public static int nuclearSandboxBlastRadius() { return NUCLEAR_SANDBOX_BLAST_RADIUS.get(); }
    public static int nuclearSandboxBlocks() { return nuclearSandbox() ? NUCLEAR_SANDBOX_BLOCKS.get() : 0; }

    public static boolean nuclearSandboxDamage() { return nuclearSandbox() && NUCLEAR_SANDBOX_DAMAGE.get(); }
    public static boolean nuclearSandboxInstability() { return nuclearSandbox() && NUCLEAR_SANDBOX_INSTABILITY.get(); }
    public static boolean nuclearSandboxMeltdown() { return nuclearSandboxDamage() && NUCLEAR_SANDBOX_MELTDOWN.get(); }
    public static boolean nuclearSandboxHousing() { return nuclearSandbox() && NUCLEAR_SANDBOX_HOUSING.get(); }
    public static int nuclearSandboxDebris() { return nuclearSandbox() ? NUCLEAR_SANDBOX_DEBRIS.get() : 0; }
    public static int nuclearSandboxContamination() { return nuclearSandbox() ? NUCLEAR_SANDBOX_CONTAMINATION.get() : 0; }
    public static int nuclearSandboxEntityDamage() { return nuclearSandbox() ? NUCLEAR_SANDBOX_ENTITY_DAMAGE.get() : 0; }

    static void refresh() {
        batteryLifeFactor = BATTERY_LIFE_FACTOR.get();
        heatFurnaceFuelFactor = HEAT_FURNACE_FUEL.get();
        probeDetails = PROBE_DETAILS.get();
        mods.eln.introspect.Introspect.remote = INTROSPECT_REMOTE.get();
        mods.eln.node.voxel.CableConverter.convertOnLoad = CONVERT_CABLES.get();
        mods.eln.node.voxel.VoxelNode.linksFrozen = LINKS_FROZEN.get();
        mods.eln.sim.process.destruct.Wreck.repairable = WRECKS_REPAIRABLE.get();
        mods.eln.node.voxel.RouteKind.cableAirCost = CABLE_AIR_COST.get();
        mods.eln.node.voxel.RouteKind.cableRestCost = CABLE_REST_COST.get();
        mods.eln.node.voxel.Rests.enabled = CABLE_RESTS.get();
        mods.eln.sim.Fire.COAL.lag = COAL_LAG.get();
        mods.eln.sim.Fire.COAL.kindle = COAL_KINDLE.get();
        mods.eln.sim.Fire.OIL.kindle = OIL_LIGHT.get();
        mods.eln.sim.Fire.minFire = MIN_FIRE.get();
        mods.eln.sim.Ambient.depthC = DEPTH_C.get();
        mods.eln.sim.Ambient.depthPerBlock = DEPTH_PER_BLOCK.get();
        mods.eln.sim.Ambient.netherC = NETHER_C.get();
        mods.eln.bike.BikePhysics.VMAX_POWERED = BIKE_POWERED.get() / 20;
        mods.eln.bike.BikePhysics.VMAX_PEDALLING = BIKE_PEDALLING.get() / 20;
        mods.eln.bike.BikePhysics.AVERAGE_TICKS = Math.max(1, (int) Math.round(BIKE_WINDOW.get() * 20));
        mods.eln.bike.BikePhysics.MOTOR_WATTS = BIKE_MOTOR.get();
        mods.eln.bike.ElectricBike.STILL_TICKS = (int) Math.round(BIKE_TIP_DELAY.get() * 20);
        mods.eln.bike.ElectricBike.TIP_CHANCE = (float) (double) BIKE_TIP_CHANCE.get();
        mods.eln.bike.BikePhysics.CRASH_SPEED = BIKE_CRASH.get() / 20;
        mods.eln.bike.BikePhysics.JUMP_VY = mods.eln.bike.BikePhysics.velocityForPeak(BIKE_JUMP.get());
        mods.eln.bike.BikePhysics.STEP_HEIGHT = (float) (double) BIKE_STEP.get();
        mods.eln.bike.BikePhysics.TURN_PER_TICK = (float) (double) BIKE_TURN.get();
        mods.eln.bike.BikePhysics.TURN_AT_TOP = (float) (double) BIKE_TURN_TOP.get();
        mods.eln.bike.BikePhysics.LAMP_WATTS = BIKE_LAMP.get();
        mods.eln.bike.BikeType.terrainStep = (float) (double) TERRAIN_STEP.get();
        mods.eln.bike.BikeType.terrainJumpVy = mods.eln.bike.BikePhysics.velocityForPeak(TERRAIN_JUMP.get());
        mods.eln.bike.BikeType.terrainWatts = TERRAIN_MOTOR.get();
        Eln.autominerRange = AUTOMINER_RANGE.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.powerW = ANVIL_POWER.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.joulesPerUnit = ANVIL_UNIT.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.joulesPerName = ANVIL_NAME.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.resume = ANVIL_RESUME.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.plateau = ANVIL_PLATEAU.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.sag = ANVIL_SAG.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.bursts = ANVIL_BURSTS.get();
        mods.eln.anvil.ElectricalAnvilDescriptor.burstGapS = ANVIL_GAP.get();
        mods.eln.transparentnode.capacitorbank.CapacitorBankDescriptor.farads = BANK_FARADS.get();
        mods.eln.transparentnode.capacitorbank.CapacitorBankDescriptor.ratedVolts = BANK_VOLTS.get();
        mods.eln.transparentnode.capacitorbank.CapacitorBankDescriptor.leakTauS = BANK_LEAK.get();
        powerCapacitorLeakTauS = POWER_CAP_LEAK.get();
        mods.eln.oil.OilLakeStructure.sizeMultiplier = LAKE_SIZE.get();
        mods.eln.oil.OilRecovery.fullAt = FULL_AT.get();
        mods.eln.oil.OilRecovery.steamShare = STEAM_SHARE.get();
        mods.eln.oil.OilRecovery.seepShare = SEEP_SHARE.get();
        mods.eln.oil.OilRecovery.steamKgPerBucket = STEAM_PER_BUCKET.get();
        if (mods.eln.Eln.sixNodeItem != null)   // (config can load before the devices register; they take it from the field)
            for (Object d : mods.eln.Eln.sixNodeItem.all().values())
                if (d instanceof mods.eln.sixnode.powercapacitorsix.PowerCapacitorSixDescriptor p) p.dischargeTao = powerCapacitorLeakTauS;
    }
}
