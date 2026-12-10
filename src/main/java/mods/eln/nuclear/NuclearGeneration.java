package mods.eln.nuclear;

import mods.eln.fluid.FluidWorld;
import mods.eln.mechanical.ShaftSteamTurbineElement;
import mods.eln.oil.BoilerElement;
import mods.eln.oil.InlinePumpElement;
import mods.eln.oil.PlantCondenserElement;
import mods.eln.oil.SteamGeneratorElement;
import mods.eln.oil.SubmersiblePumpElement;
import net.minecraft.nbt.CompoundTag;

/** Quantized server readings. Electrical power is available on a dedicated direct-drive circuit. */
record NuclearGeneration(int ratedThermal, int requestedThermal, int actualThermal, int electric, int net,
                         boolean netAvailable, int limits, int sourcePressure) {
    static final NuclearGeneration OFFLINE = new NuclearGeneration(0, 0, 0, -1, 0, false, 0, 0);

    int thermalPercent() {
        return ratedThermal == 0 ? 0 : (int) Math.clamp(Math.round(100.0 * actualThermal / ratedThermal), 0, 100);
    }

    enum Limit {
        STOPPED, CAP, RODS, WATER, STEAM, FUEL, SPENT, INLET, OUTLET, TURBINE, LOAD, GENERATOR_CAP, HEAT_TRANSFER;

        int bit() { return 1 << ordinal(); }
    }

    static NuclearGeneration sample(NuclearReactorController reactor, NuclearReactorFluid fluid, NuclearOperation operation,
                                    int grade, int ratedWatts, int thermalWatts, boolean running) {
        int requested = ratedWatts * operation.requestedPercent() / 100;
        int flags = running ? 0 : Limit.STOPPED.bit();
        if (grade == 0) flags |= Limit.FUEL.bit();
        if (operation.requestedPercent() > operation.limit()) flags |= Limit.CAP.bit();
        if (operation.positions() != operation.targets()) flags |= Limit.RODS.bit();
        if (operation.automaticLimit() == NuclearOperation.AutoLimit.WATER || operation.automaticLimit() == NuclearOperation.AutoLimit.BOTH
            || fluid.water() < NuclearReactorWork.minimumWater(Math.max(NuclearGrade.BASE, grade))) flags |= Limit.WATER.bit();
        if (operation.automaticLimit() == NuclearOperation.AutoLimit.STEAM || operation.automaticLimit() == NuclearOperation.AutoLimit.BOTH)
            flags |= Limit.STEAM.bit();
        if (running && !reactor.manualSandbox()
            && fluid.heatTransferLimit() < Math.min(operation.requestedPercent(), operation.limit())) flags |= Limit.HEAT_TRANSFER.bit();
        if (!reactor.inventory().hasSpentRoom()) flags |= Limit.SPENT.bit();
        if (!fluid.inletConnected()) flags |= Limit.INLET.bit();
        if (!fluid.outletConnected()) flags |= Limit.OUTLET.bit();

        var steam = FluidWorld.devicesOn(fluid.equipmentPort(false));
        var feed = FluidWorld.devicesOn(fluid.equipmentPort(true));
        boolean dedicated = steam.stream().noneMatch(device -> device instanceof BoilerElement
            || device instanceof NuclearReactorController other && other != reactor);
        boolean shaft = steam.stream().anyMatch(ShaftSteamTurbineElement.class::isInstance);
        boolean sharedFeed = feed.stream().anyMatch(device -> device instanceof BoilerElement
            || device instanceof NuclearReactorController other && other != reactor);
        double watts = 0, auxiliary = 0, rating = 0;
        for (var device : steam) {
            if (device instanceof SteamGeneratorElement turbine && !turbine.isBurnt()) {
                watts += Math.max(0, turbine.source.getEffectiveP());
                rating += turbine.ratedElectricalWatts();
                if (turbine.inletReliefVenting()) flags |= Limit.STEAM.bit();
            }
        }
        for (var device : feed) {
            if (device instanceof SubmersiblePumpElement pump && !pump.isBurnt()) auxiliary += pump.motor.getP();
            if (device instanceof InlinePumpElement pump && !pump.isBurnt()) auxiliary += pump.measuredWatts();
        }
        if (rating == 0 && !shaft) flags |= Limit.TURBINE.bit();
        if (rating > 0 && watts >= .98 * rating) flags |= Limit.GENERATOR_CAP.bit();
        if (rating > 0 && requested > 0 && fluid.steamBar() >= 5 && watts < .02 * rating) flags |= Limit.LOAD.bit();
        boolean grossAvailable = dedicated && !shaft && rating > 0;
        boolean netMeasured = grossAvailable && !sharedFeed && steam.stream().noneMatch(PlantCondenserElement.class::isInstance);
        return new NuclearGeneration(ratedWatts, requested, thermalWatts, grossAvailable ? (int) Math.round(watts) : -1,
            netMeasured ? (int) Math.round(watts - auxiliary) : 0, netMeasured, flags,
            (int) Math.round(Math.clamp(100 * fluid.sourceSteamBar(), 0, Integer.MAX_VALUE)));
    }

    CompoundTag write() {
        var tag = new CompoundTag();
        tag.putInt("rated", ratedThermal);
        tag.putInt("requested", requestedThermal);
        tag.putInt("thermal", actualThermal);
        tag.putInt("electrical", electric);
        tag.putInt("net", net);
        tag.putBoolean("net_available", netAvailable);
        tag.putInt("limits", limits);
        tag.putInt("source_pressure", sourcePressure);
        return tag;
    }

    static NuclearGeneration read(CompoundTag tag) {
        return new NuclearGeneration(tag.getIntOr("rated", 0), tag.getIntOr("requested", 0), tag.getIntOr("thermal", 0),
            tag.getIntOr("electrical", -1), tag.getIntOr("net", 0), tag.getBooleanOr("net_available", false),
            tag.getIntOr("limits", 0), tag.getIntOr("source_pressure", 0));
    }
}
