package mods.eln.nuclear;

import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import mods.eln.Eln;
import mods.eln.api.Brownout;
import mods.eln.api.MachineSpec;
import mods.eln.api.RelativeFace;
import mods.eln.api.element.ElementMachine;
import mods.eln.api.element.Machines;
import mods.eln.misc.Direction;
import mods.eln.misc.LRDU;
import mods.eln.misc.Utils;
import mods.eln.node.NodePeriodicPublishProcess;
import mods.eln.node.transparent.MachineSwitch;
import mods.eln.node.transparent.TransparentNode;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import mods.eln.node.transparent.TransparentNodeElement;
import mods.eln.node.transparent.TransparentNodeElementInventory;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.ThermalLoad;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Server-owned fictional grade processor driven by EA's delivered-energy machine API. */
public final class CentrifugeElement extends TransparentNodeElement {
    private final CentrifugeWork work = new CentrifugeWork();
    private final MachineSwitch onOff = new MachineSwitch();
    private final TransparentNodeElementInventory items = new TransparentNodeElementInventory(2, 64, this) {
        @Override public int[] getAccessibleSlotsFromSide(int side) { return new int[]{0, 1}; }
        @Override public boolean canInsertItem(int slot, ItemStack stack, int side) {
            return slot == 0 && !NuclearProcessing.upgraded(stack).isEmpty();
        }
        @Override public boolean canExtractItem(int slot, ItemStack stack, int side) { return slot == 1; }
    };
    public final ElementMachine machine;

    public CentrifugeElement(TransparentNode node, TransparentNodeDescriptor descriptor) {
        super(node, descriptor);
        machine = Machines.forElement(this, MachineSpec.consumer(Eln.MVU).ratedWatts(2000)
            .onBrownout(Brownout.SLOW).burnsOnOvervoltage(Machines.BURNS_OUT)
            .power(RelativeFace.LEFT, RelativeFace.RIGHT).build());
        slowProcessList.add(dt -> work.tick(items, 0, 1, onOff.on, machine.ratedJoulesPerTick(), machine::takeJoules));
        slowProcessList.add(new NodePeriodicPublishProcess(node, 0.5, 0));
    }
    @Override public Container getInventory() { return items; }
    @Override public boolean hasGui() { return true; }
    @Override public void initialize() { connect(); }
    @Override public boolean onBlockActivated(Player player, Direction side, float x, float y, float z) {
        return onOff.activated(this, player, ((CentrifugeDescriptor) transparentNodeDescriptor).toggle, x, y, z);
    }
    @Override public ElectricalLoad getElectricalLoad(Direction side, LRDU lrdu) { return machine.electricalLoad(side, lrdu); }
    @Override public ThermalLoad getThermalLoad(Direction side, LRDU lrdu) { return null; }
    @Override public int getConnectionMask(Direction side, LRDU lrdu) { return machine.connectionMask(side, lrdu); }
    @Override public String multiMeterString(Direction side) { return Utils.plotUIP(machine.volts(), machine.amps()); }
    @Override public String thermoMeterString(Direction side) { return ""; }
    @Override public Map<String, String> getWaila() { return machine.wailaLines(); }
    @Override public void writeToNBT(CompoundTag tag) {
        super.writeToNBT(tag); onOff.write(tag);
        CompoundTag saved = new CompoundTag(); work.write(saved); tag.put("centrifugeWork", saved);
    }
    @Override public void readFromNBT(CompoundTag tag) {
        super.readFromNBT(tag); onOff.read(tag); work.read(tag.getCompoundOrEmpty("centrifugeWork"));
    }
    @Override public void networkSerialize(DataOutputStream stream) {
        super.networkSerialize(stream);
        try { stream.writeDouble(work.paidJoules()); stream.writeDouble(machine.watts()); stream.writeBoolean(onOff.on); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
}
