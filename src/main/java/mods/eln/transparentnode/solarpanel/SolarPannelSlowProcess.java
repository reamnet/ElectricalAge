package mods.eln.transparentnode.solarpanel;


import mods.eln.misc.Coordonate;
import mods.eln.misc.Utils;
import mods.eln.sim.IProcess;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

public class SolarPannelSlowProcess implements IProcess {
    SolarPanelElement solarPannel;

    public SolarPannelSlowProcess(SolarPanelElement solarPannel) {
        this.solarPannel = solarPannel;
    }

    double timeCounter = 0;
    final double timeCounterRefreshMax = 0.2;
    /** Light at the last refresh (0..1), for the heat balance between refreshes. */
    double light = 0;

    /**
     * Every 0.1-0.2 s: the light, and the panel's curve at that light and the panel's temperature. Every tick: the
     * panel's heat balance (sunlight absorbed, minus what the panel delivers, cooled by the air; wind and rain cool
     * it faster). Baughn's option B+ (board #79).
     */
    @Override
    public void process(double time) {
        timeCounter -= time;
        SolarPanelElement p = solarPannel;
        if (timeCounter < 0) {
            light = getSolarLight();
            if (p.arraySource != null) p.arraySource.setLightFactor(light);
            else p.pv.curve().at(light, p.panelCelsius());
            p.coolPanel(light);
            timeCounter += Math.random() * timeCounterRefreshMax / 2 + timeCounterRefreshMax / 2;
        }
        // what it delivers leaves; what it takes in when driven backwards (through its bypass, by a reversed battery or a
        // string) and its terminals' I^2 R stay as heat
        double i = p.panelCurrent();
        double absorbed = light * p.descriptor.absorbedAtFullSun() - p.panelPower() + i * i * 2 * p.descriptor.electricalRs;
        p.panelHeat.moveEnergyTo(absorbed * time);
    }

    public SolarRay.Result lastTrace = new SolarRay.Result(0, 0, 0, false);

    /** The source's sampling point follows the array front and its saved pitch. */
    public Vec3 sampleOrigin() {
        double[] offset = {solarPannel.descriptor.solarOffsetX, solarPannel.descriptor.solarOffsetY, solarPannel.descriptor.solarOffsetZ};
        solarPannel.front.rotateFromXN(offset);
        return Utils.getVec05(solarPannel.node.coordonate).add(solarPannel.roofMount.point(new Vec3(offset[0], offset[1], offset[2])));
    }

    public static double weatherMultiplier(double rain, double thunder) {
        if (!Double.isFinite(rain) || !Double.isFinite(thunder)) return 0;
        return (1 - .5 * Math.clamp(rain, 0, 1)) * (1 - .5 * Math.clamp(thunder, 0, 1));
    }

    public double getSolarLight() {
        lastTrace = new SolarRay.Result(0, 0, 0, false);
        Coordonate coordonate = solarPannel.node.coordonate;
        if (!coordonate.getWorldExist()) return 0;
        double solarAlpha = getSolarAlpha();
        if (!Double.isFinite(solarAlpha) || solarAlpha < 0 || solarAlpha >= Math.PI) return 0;
        if (!Utils.isEmpty(solarPannel.getInventory().getItem(SolarPanelElement.trackerSlotId)))
            solarPannel.panelAlpha = solarPannel.descriptor.alphaTrunk(solarPannel.roofMount.targetAlpha(solarAlpha));
        double light = solarPannel.roofMount.incidence(solarPannel.panelAlpha, solarAlpha);
        if (light <= 0) return 0;
        Level world = coordonate.world();
        // Preserve destination local/graded weather integration, with bounded finite provider values.
        double[] weather = Utils.weatherAt(world, coordonate.pos());
        if (weather == null || weather.length < 2) return 0;
        light *= weatherMultiplier(weather[0], weather[1]);
        if (light <= 0) return 0;
        lastTrace = SolarWorldRay.trace(world, sampleOrigin(), solarAlpha);
        return light * lastTrace.transmission();
    }

    public static double getSolarAlpha(Level world) {
        return toSolarAlpha(mods.eln.misc.Utils.sunAngleRadians(world)); // 1.12 getCelestialAngleRadians(0)
    }

    private static double toSolarAlpha(double alpha) {
        if (alpha < Math.PI / 2 * 3) {
            alpha += Math.PI / 2;
        } else {
            alpha -= Math.PI / 2 * 3;
        }
        //return ((((world.getWorldTime()%24000)*12.0/13.0 +500 ) / 24000.0) )% 1.0 * Math.PI*2;
        return alpha;
    }

    /** The sun's angle as this panel sees it (a Stasis field's own sun: Utils.daylightSource). */
    public double getSolarAlpha() {
        Coordonate c = solarPannel.node.coordonate;
        return toSolarAlpha(Utils.sunAngleRadians(c.world(), c.pos()));
    }
}
