package mods.eln.nuclear;

import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import mods.eln.Eln;
import mods.eln.ElnConfig;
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
import mods.eln.sim.ElectricalLoad;
import mods.eln.sim.ThermalLoad;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;

import static mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT;

/** The server-owned inventory, switch and electrical work of a fictional rod former. */
public final class RodFormerElement extends TransparentNodeElement {
    public static final double RATED_WATTS = 2000;
    private static final String WORK_TAG = "rodFormerWork";

    private final MachineSwitch onOff = new MachineSwitch();
    private final RodFormerInventory items = new RodFormerInventory(this);
    private RodFormerWork work = new RodFormerWork(ElnConfig.rodFormerJoules());
    private boolean paidThisTick;
    public final ElementMachine machine;

    public RodFormerElement(TransparentNode node, TransparentNodeDescriptor descriptor) {
        super(node, descriptor);
        machine = Machines.forElement(this, MachineSpec.consumer(Eln.MVU).ratedWatts(RATED_WATTS)
            .onBrownout(Brownout.SLOW).burnsOnOvervoltage(Machines.BURNS_OUT)
            .power(RelativeFace.LEFT, RelativeFace.RIGHT).build());
        slowProcessList.add(dt -> processWork());
        slowProcessList.add(new NodePeriodicPublishProcess(node, 0.5, 0));
    }

    private void processWork() {
        double cost = ElnConfig.rodFormerJoules();
        if (work.costJoules() != cost) work = new RodFormerWork(cost);
        double before = machine.joulesTaken();
        work.tick(items, onOff.on && !isBurnt(), machine.ratedJoulesPerTick(), machine::takeJoules);
        paidThisTick = machine.joulesTaken() > before;
    }

    public RodFormerDisplay display() {
        return new RodFormerDisplay(displayState(), work.progress(), Math.max(0, Utils.finiteOr(machine.watts(), 0)));
    }

    private RodFormerDisplay.State displayState() {
        if (isBurnt()) return RodFormerDisplay.State.FAULT;
        if (!onOff.on) return RodFormerDisplay.State.OFF;
        if (paidThisTick) return RodFormerDisplay.State.WORKING;
        var product = RodFormerRecipe.assemble(items.getItem(BLANK_SLOT), items.getItem(CONCENTRATE_SLOT));
        if (product.isEmpty()) return RodFormerDisplay.State.IDLE;
        return RodFormerWork.hasSpace(items, product)
            ? RodFormerDisplay.State.WAITING_FOR_POWER : RodFormerDisplay.State.BLOCKED;
    }

    @Override public Container getInventory() { return items; }
    @Override public boolean hasGui() { return true; }
    @Override public void initialize() { connect(); }

    @Override
    public void inventoryChange(Container inventory) {
        work.invalidateChangedInputs(items);
    }

    @Override
    public boolean onBlockActivated(Player player, Direction side, float x, float y, float z) {
        return onOff.activated(this, player, ((RodFormerDescriptor) transparentNodeDescriptor).toggle, x, y, z);
    }

    @Override public ElectricalLoad getElectricalLoad(Direction side, LRDU lrdu) { return machine.electricalLoad(side, lrdu); }
    @Override public ThermalLoad getThermalLoad(Direction side, LRDU lrdu) { return null; }
    @Override public int getConnectionMask(Direction side, LRDU lrdu) { return machine.connectionMask(side, lrdu); }
    @Override public String multiMeterString(Direction side) { return Utils.plotUIP(machine.volts(), machine.amps()); }
    @Override public String thermoMeterString(Direction side) { return ""; }
    @Override public Map<String, String> getWaila() { return machine.wailaLines(); }

    @Override
    public void writeToNBT(CompoundTag tag) {
        super.writeToNBT(tag);
        onOff.write(tag);
        work.invalidateChangedInputs(items);
        var saved = new CompoundTag();
        work.write(saved);
        if (!saved.isEmpty()) tag.put(WORK_TAG, saved);
        else tag.remove(WORK_TAG);
    }

    @Override
    public void readFromNBT(CompoundTag tag) {
        super.readFromNBT(tag);
        onOff.read(tag);
        work.read(tag.getCompoundOrEmpty(WORK_TAG));
        work.invalidateChangedInputs(items);
    }

    @Override
    public void networkSerialize(DataOutputStream stream) {
        super.networkSerialize(stream);
        try {
            display().write(stream);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
