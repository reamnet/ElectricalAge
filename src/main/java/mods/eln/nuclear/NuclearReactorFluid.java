package mods.eln.nuclear;

import mods.eln.fluid.FluidSaves;
import mods.eln.fluid.FluidWorld;
import mods.eln.node.voxel.PipePart;
import mods.eln.sim.PhysicalConstant;
import mods.eln.sim.fluid.EaUnits;
import mods.eln.sim.fluid.FluidDevice;
import mods.eln.sim.fluid.FluidEdge;
import mods.eln.sim.fluid.FluidNode;
import mods.eln.sim.fluid.Water;
import mods.eln.sim.nbt.NbtThermalLoad;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** Books the reactor's game heat against the existing EA shell load and fluid network. */
final class NuclearReactorFluid {
    static final double REARM_K = 333.15;
    static final double RATED_WATER_KG = 2;
    private static final double INDUSTRIAL_FULL_HEAT_K = 650;
    private static final double INDUSTRIAL_PAUSE_HEAT_K = 750;
    private static final double INDUSTRIAL_SOURCE_HEADROOM_BAR = 8;
    private static final double LEGACY_PORT_K = 6e-11;
    private static final double LEGACY_OUTLET_RELIEF_PA = 20e5;
    private static final double INDUSTRIAL_PORT_K = PipePart.LARGE_END_K;
    private static final double MAX_INTAKE_KG = 0.03;
    private static final double VESSEL_VOLUME = 0.008;
    private static final double STUB_VOLUME = 0.001;

    final NbtThermalLoad shell = new NbtThermalLoad("shell", 0, 0.1, 1, 700);
    final FluidNode vessel;
    private final FluidNode feed;
    private final FluidNode dome;
    private final FluidDevice.Link legacyCheck, industrialCheck;
    private FluidDevice.Link steamCheck;
    private final FluidDevice.Vent legacyOutletRelief;
    private final List<FluidDevice.Vent> legacyVents;
    private double steamRate;
    private double coolantRate;

    NuclearReactorFluid(int y) {
        vessel = new FluidNode(VESSEL_VOLUME, y, 2.5, false);
        feed = FluidNode.air(STUB_VOLUME, y, 1);
        dome = new FluidNode(STUB_VOLUME, y + 2, 1, false);
        legacyCheck = new FluidDevice.Link(vessel, 1, dome, 1, LEGACY_PORT_K).kind(FluidEdge.Kind.CHECK);
        industrialCheck = new FluidDevice.Link(vessel, 1, dome, 1, INDUSTRIAL_PORT_K).kind(FluidEdge.Kind.CHECK);
        steamCheck = legacyCheck;
        // Leave headroom below the compact turbine's 25 bar protection with the upstream condensate return.
        legacyOutletRelief = new FluidDevice.Vent(dome, 1, 2 * LEGACY_PORT_K);
        legacyOutletRelief.open = 1;
        legacyOutletRelief.gasOnly = true;
        legacyOutletRelief.setPa = LEGACY_OUTLET_RELIEF_PA;
        legacyVents = List.of(legacyOutletRelief);
    }

    List<FluidDevice.FluidPort> ports(NuclearReactorFootprint footprint, boolean industrial) {
        double conductance = industrial ? INDUSTRIAL_PORT_K : LEGACY_PORT_K;
        return List.of(port(feed, footprint.waterInlet(), 0.5, conductance), port(dome, footprint.steamOutlet(), 1, conductance));
    }

    private static FluidDevice.FluidPort port(FluidNode node, NuclearReactorFootprint.Port location, double draw, double conductance) {
        return new FluidDevice.FluidPort(node, location.position().asLong(), location.outward().toEnumFacing().get3DDataValue(),
            draw, conductance);
    }

    List<FluidDevice.Link> links() { return List.of(steamCheck); }

    List<FluidDevice.Vent> vents() { return industrial() ? List.of() : legacyVents; }

    private boolean outletEdge(FluidEdge edge) {
        return edge != steamCheck.edge && edge != legacyOutletRelief.edge;
    }

    boolean setIndustrial(boolean industrial) {
        var check = industrial ? industrialCheck : legacyCheck;
        if (check == steamCheck) return false;
        check.open = steamCheck.open;
        steamCheck = check;
        return true;
    }

    boolean industrial() { return steamCheck == industrialCheck; }

    double water() { return Math.clamp(vessel.mLiquid() / RATED_WATER_KG, 0, 1); }
    double shellKelvin() { return shell.Tc + PhysicalConstant.Tref; }
    double steamRate() { return steamRate; }
    double steamBar() { return dome.pressureAt(1) / 100_000; }
    double sourceSteamBar() { return vessel.pressureAt(1) / 100_000; }

    double pressureForControl() {
        // A restriction can leave the outlet at ordinary pressure while the source vessel builds pressure.
        return industrial() ? Math.max(steamBar(), sourceSteamBar() - INDUSTRIAL_SOURCE_HEADROOM_BAR) : steamBar();
    }

    int heatTransferLimit() {
        if (!industrial()) return NuclearOperation.FULL;
        double hottest = Math.max(shellKelvin(), vessel.T());
        return (int) Math.clamp(100 * (INDUSTRIAL_PAUSE_HEAT_K - hottest)
            / (INDUSTRIAL_PAUSE_HEAT_K - INDUSTRIAL_FULL_HEAT_K), 0, 100);
    }
    double coolantRate() { return coolantRate; }
    boolean inletConnected() { return !FluidWorld.edgesOf(feed).isEmpty(); }
    boolean outletConnected() { return FluidWorld.edgesOf(dome).stream().anyMatch(this::outletEdge); }
    FluidNode equipmentPort(boolean inlet) { return inlet ? feed : dome; }

    boolean fillWaterBucket() {
        double kg = 1000 * EaUnits.KG_PER_MB_WATER;
        if (waterRoom() < kg) return false;
        EaUnits.addWater(vessel, kg, shell.ambient + PhysicalConstant.Tref, false);
        return true;
    }

    private double waterRoom() { return Math.max(0, RATED_WATER_KG - vessel.mWater); }

    void beforeStep(double dt) {
        // The intake stub may see a mixed network. Transfer only its measured liquid water and the exact enthalpy removed.
        double energy = feed.energy;
        double water = EaUnits.drainLiquid(feed, Math.min(MAX_INTAKE_KG, waterRoom()));
        coolantRate = dt > 0 ? water / dt : 0;
        if (water > 0) {
            vessel.mWater += water;
            vessel.energy += energy - feed.energy;
            vessel.update();
        }
        steamCheck.open = vessel.T() >= Water.TB && vessel.mVapour() > 0 ? 1 : 0;
    }

    void exchangeHeat(int joules) {
        shell.integrateEnergy(joules);
        vessel.wallT = shellKelvin();
        vessel.wallUA = (industrial() ? 3600 : 200) * (0.05 + 0.95 * Math.min(1, water() / 0.25));
    }

    void afterStep() {
        shell.integrateEnergy(-vessel.wallJ);
        double vapour = 0;
        for (FluidEdge edge : FluidWorld.edgesOf(dome)) {
            if (outletEdge(edge)) vapour += edge.a == dome ? edge.fVapour : -edge.fVapour;
        }
        steamRate = Math.max(0, vapour) / EaUnits.KG_PER_MB_STEAM;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        shell.writeToNBT(tag, "");
        FluidSaves.put(tag, "vessel", vessel);
        FluidSaves.put(tag, "feed", feed);
        FluidSaves.put(tag, "dome", dome);
        return tag;
    }

    void load(CompoundTag tag) {
        shell.readFromNBT(tag, "");
        if (shellKelvin() <= 0 || shellKelvin() > NuclearReactorStatus.MAX_SHELL_K) shell.Tc = 0;
        restore(tag, "vessel", vessel);
        restore(tag, "feed", feed);
        restore(tag, "dome", dome);
        // The vessel can receive only water. A foreign/corrupt save must not supply that material to the outlet.
        if (vessel.mAir != 0 || vessel.extra != null) vessel.fill(0, 0, Water.T_AMBIENT);
    }

    private static void restore(CompoundTag tag, String name, FluidNode node) {
        var saved = FluidSaves.array(tag, name);
        if (saved != null) {
            FluidSaves.restore(node, saved);
            node.update();
        }
    }
}
