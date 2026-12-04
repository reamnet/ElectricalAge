package mods.eln.transparentnode.windturbine;

import mods.eln.Eln;
import mods.eln.i18n.I18N;
import mods.eln.misc.Direction;
import mods.eln.misc.LRDU;
import mods.eln.misc.Utils;
import mods.eln.item.Lockable;
import mods.eln.item.Lockout;
import mods.eln.node.DeviceTelemetry;
import mods.eln.node.RemoteSwitch;
import mods.eln.node.TelemetryDevice;
import mods.eln.node.NodeBase;
import mods.eln.node.NodePeriodicPublishProcess;
import mods.eln.node.transparent.TransparentNode;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import mods.eln.node.transparent.TransparentNodeElement;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.ThermalLoad;
import mods.eln.sim.mna.component.PowerSource;
import mods.eln.sim.nbt.NbtElectricalLoad;
import mods.eln.sim.renewable.PmgWindSource;
import mods.eln.sim.nbt.NbtThermalLoad;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;

import java.io.DataOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class WindTurbineElement extends TransparentNodeElement implements TelemetryDevice, RemoteSwitch, Lockable {
    private final NbtElectricalLoad positiveLoad = new NbtElectricalLoad("positiveLoad");
    final PowerSource powerSource;
    public final PmgWindSource pmg;
    private final Lockout lockout = new Lockout();
    private boolean enabled = true;
    private final NbtThermalLoad winding = new NbtThermalLoad("pmgWinding");
    private final WindTurbineSlowProcess slowProcess = new WindTurbineSlowProcess("slowProcess", this);
    final WindTurbineDescriptor descriptor;
    private Direction cableFront = Direction.ZP;

    public WindTurbineElement(TransparentNode transparentNode, TransparentNodeDescriptor descriptor) {
        super(transparentNode, descriptor);

        this.descriptor = (WindTurbineDescriptor) descriptor;
        pmg = this.descriptor.permanentMagnet
            ? new PmgWindSource("pmg", positiveLoad, this.descriptor.nominalPower, 10, Eln.LVU, 25) : null;
        powerSource = pmg == null ? new PowerSource("powerSource", positiveLoad) : null;

        electricalLoadList.add(positiveLoad);
        electricalComponentList.add(pmg == null ? powerSource : pmg.getTerminal());
        if (pmg != null) {
            electricalComponentList.add(new mods.eln.sim.mna.component.Resistor(positiveLoad, null).setR(1e10));
            winding.C = 3200;
            winding.Rp = 0.08;
            thermalLoadList.add(winding);
            electricalProcessList.add(dt -> {
                winding.moveEnergyTo(dt * pmg.getLossWatts());
                pmg.getRotor().process(dt);
            });
        }
        slowProcessList.add(new NodePeriodicPublishProcess(transparentNode, pmg == null ? 4 : .5, 0));
        slowProcessList.add(slowProcess);
    }

    @Override
    public ElectricalLoad getElectricalLoad(Direction side, LRDU lrdu) {
        if (lrdu != LRDU.Down) return null;
        if (side == cableFront.left()) return positiveLoad;
        return null;
    }

    @Override
    public ThermalLoad getThermalLoad(Direction side, LRDU lrdu) {
        return null;
    }

    @Override
    public int getConnectionMask(Direction side, LRDU lrdu) {
        if (lrdu != LRDU.Down) return 0;
        if (side == cableFront.left()) return NodeBase.maskElectricalPower;
        if (side == cableFront.right() && !grounded) return NodeBase.maskElectricalPower;
        return 0;
    }

    @Override
    public String multiMeterString(Direction side) {
        return pmg != null ? Utils.plotPower("Output: ", pmg.getElectricalPower()) + Utils.plotVolt(" ", positiveLoad.getU()) : null;
    }

    @Override
    public String thermoMeterString(Direction side) {
        return pmg != null ? Utils.plotCelsius("Winding: ", winding.Tc) : null;
    }

    @Override
    public void initialize() {
        setPhysicalValue();
        if (powerSource != null) powerSource.setImax(descriptor.nominalPower * 5 / descriptor.maxVoltage);
        connect();
    }

    @Override public void connectJob() {
        super.connectJob();
        if (pmg != null && !node.isDestructing()) {
            Eln.simulator.mna.addProcess(pmg);
            WindFarm.INSTANCE.getLive().add(this);
        }
    }

    @Override public void disconnectJob() {
        if (pmg != null) {
            WindFarm.INSTANCE.getLive().remove(this);
            Eln.simulator.mna.removeProcess(pmg);
        }
        super.disconnectJob();
    }

    private void setPhysicalValue() {
        descriptor.cable.applyTo(positiveLoad);
    }

    /** The wrench turns its terminals a quarter turn round the mast (the rotor faces the wind, not a front). */
    @Override
    public boolean wrenchTurn(Player player) {
        cableFront = cableFront.right();
        reconnect();
        needPublish();
        return true;
    }

    @Override
    public boolean onBlockActivated(Player entityPlayer, Direction side, float vx, float vy, float vz) {
        return pmg != null && Lockout.tryUse(this, coordonate(), entityPlayer);
    }

    public boolean isEnabled() { return enabled; }
    @Override public Lockout getLockout() { return lockout; }
    @Override public void lockoutChanged() {
        if (lockout.isLocked()) setRemoteClosed(false);
        needPublish();
    }
    @Override public boolean setRemoteClosed(boolean closed) {
        if (pmg == null || closed && (lockout.isLocked() || isBurnt())) return false;
        enabled = closed;
        pmg.setArmed(closed);
        needPublish();
        return true;
    }

    @Override
    public void networkSerialize(DataOutputStream stream) {
        super.networkSerialize(stream);
        try {
            stream.writeFloat((float) slowProcess.getWind());
            double spin = pmg == null ? powerSource.getP() / descriptor.nominalPower : pmg.getSpeed() / pmg.getRatedSpeed();
            stream.writeFloat((float) (pmg == null ? spin : spin * spin));
            node.lrduCubeMask.getTranslate(Direction.YN).serialize(stream);
            if (pmg != null) stream.writeFloat((float) WindFarm.INSTANCE.turn(180.0, slowProcess.yaw));
        } catch (IOException e) {

            e.printStackTrace();
        }
    }

    @Override
    public void writeToNBT(CompoundTag nbt) {
        super.writeToNBT(nbt);
        cableFront.writeToNBT(nbt, "cableFront");
        if (pmg != null) {
            pmg.writeToNBT(nbt, "pmg");
            nbt.putBoolean("pmgEnabled", enabled);
            lockout.writeToNBT(nbt);
        }
        Utils.println(cableFront);
    }

    @Override
    public void readFromNBT(CompoundTag nbt) {
        super.readFromNBT(nbt);
        cableFront = Direction.readFromNBT(nbt, "cableFront");
        if (pmg != null) {
            pmg.readFromNBT(nbt, "pmg");
            lockout.readFromNBT(nbt);
            enabled = nbt.getBooleanOr("pmgEnabled", true) && !lockout.isLocked();
        }
        Utils.println(cableFront);
    }

    @Override
    public Map<String, String> getWaila() {
        if (pmg != null) return mods.eln.compat.jade.ProbeLines.of()
            .headline(I18N.tr("State"), telemetry().getState())
            .headline(I18N.tr("Power"), Utils.plotPower("", pmg.getElectricalPower()))
            .detail(I18N.tr("Voltage"), Utils.plotVolt("", positiveLoad.getU()))
            .detail(I18N.tr("Rotor"), String.format(java.util.Locale.ROOT, "%.0f rpm", rpm()))
            .detail(I18N.tr("Blade pitch"), String.format(java.util.Locale.ROOT, "%.0f°", pmg.getPitch()));
        return mods.eln.compat.jade.ProbeLines.of()
            .headline(I18N.tr("Generating"), slowProcess.getWind() > 0 ? I18N.tr("Yes") : I18N.tr("No"))
            .headline(I18N.tr("Power"), Utils.plotPower("", powerSource.getEffectiveP()))
            .detail(I18N.tr("Voltage"), Utils.plotVolt("", powerSource.getU()));
    }

    double rpm() { return pmg.getSpeed() * 60 / (2 * Math.PI); }

    @Override public DeviceTelemetry telemetry() {
        Map<String, Double> readings = new LinkedHashMap<>();
        double watts = pmg != null ? pmg.getElectricalPower() : powerSource.getEffectiveP();
        readings.put("power_w", watts);
        readings.put("voltage_v", positiveLoad.getU());
        readings.put("wind_mps", slowProcess.getWind());
        if (pmg != null) {
            readings.put("rotor_rpm", rpm());
            readings.put("blade_pitch_deg", pmg.getPitch());
            readings.put("winding_temperature_c", winding.Tc + mods.eln.sim.PhysicalConstant.Tamb);
        }
        String state = lockout.isLocked() ? "locked_out" : !enabled ? "isolated" :
            pmg != null && pmg.getPitch() > 89 ? "feathered" : watts > 1 ? "generating" : "idle";
        return new DeviceTelemetry(label.isEmpty() ? descriptor.name : label, readings, state, lockout.isLocked() || isBurnt());
    }
}
