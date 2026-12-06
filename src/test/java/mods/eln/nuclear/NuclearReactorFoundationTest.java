package mods.eln.nuclear;

import mods.eln.misc.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NuclearReactorFoundationTest {
    @Test
    void footprintUsesOneRotationForOccupiedCellsAndOutwardNormals() {
        BlockPos origin = new BlockPos(31, 70, 15);
        var inlets = Map.of(Direction.XN, origin.offset(1, 0, -1), Direction.XP, origin.offset(-1, 0, 1),
            Direction.ZN, origin.offset(1, 0, 1), Direction.ZP, origin.offset(-1, 0, -1));
        for (Direction front : inlets.keySet()) {
            var footprint = new NuclearReactorFootprint(origin, front);
            var distinct = new HashSet<>(footprint.cells());
            var inlet = footprint.waterInlet();
            var outlet = footprint.steamOutlet();
            assertEquals(27, distinct.size());
            assertTrue(distinct.contains(origin));
            assertEquals(inlets.get(front), inlet.position());
            assertEquals(Direction.YP, outlet.outward());
            for (var port : new NuclearReactorFootprint.Port[]{inlet, outlet}) {
                assertTrue(distinct.contains(port.position()));
                assertFalse(distinct.contains(port.position().relative(port.outward().toEnumFacing())));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> new NuclearReactorFootprint(origin, Direction.YN));
        assertThrows(IllegalArgumentException.class, () -> new NuclearReactorFootprint(origin, Direction.YP));
    }

    @Test
    void invalidCellWinsOverUnloadedCell() {
        var footprint = new NuclearReactorFootprint(BlockPos.ZERO, Direction.XN);
        var unloaded = footprint.at(0, 0, -1);
        var missing = footprint.at(2, 2, 1);
        assertEquals(NuclearReactorFootprint.Recognition.FORMED,
            footprint.recognize(pos -> NuclearReactorFootprint.CellState.OWNED));
        assertEquals(NuclearReactorFootprint.Recognition.SUSPENDED, footprint.recognize(pos -> pos.equals(unloaded)
            ? NuclearReactorFootprint.CellState.UNLOADED : NuclearReactorFootprint.CellState.OWNED));
        assertEquals(NuclearReactorFootprint.Recognition.INVALID, footprint.recognize(pos -> {
            if (pos.equals(unloaded)) return NuclearReactorFootprint.CellState.UNLOADED;
            return pos.equals(missing) ? NuclearReactorFootprint.CellState.MISMATCH : NuclearReactorFootprint.CellState.OWNED;
        }));
    }

    @Test
    void bindingRoundTripRequiresIdentity() {
        var binding = new NuclearReactorBinding(Identifier.parse("minecraft:overworld"), new BlockPos(-20, 90, 29), UUID.randomUUID());
        var exact = (CompoundTag) NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).getOrThrow();
        assertEquals(binding, NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, exact).getOrThrow());
        exact.remove("identity");
        assertTrue(NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, exact).result().isEmpty());
    }

    @Test
    void workConservesHeatAcrossStopSaveAndCompletionForEveryGrade() {
        for (int grade = 1; grade <= 3; grade++) {
            var reactor = new NuclearReactorWork();
            assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, reactor.start(grade, 1, true));
            int heat = 0;
            for (int t = 0; t < 12; t++) heat += reactor.step(true, 1);
            int remaining = reactor.remainingWork();
            int residual = reactor.residualWork();
            assertEquals(0, reactor.step(false, 0));
            assertEquals(residual, reactor.residualWork());
            reactor = NuclearReactorWork.load(reactor.save());
            assertEquals(remaining, reactor.remainingWork());
            assertEquals(NuclearReactorState.COOLDOWN, reactor.state());
            while (reactor.residualWork() > 0) heat += reactor.step(true, 1);
            assertEquals(NuclearReactorWork.Start.RESUMED, reactor.start(0, 1, true));
            for (int ticks = 0; ticks < NuclearReactorWork.DEFAULT_FUEL_TICKS && reactor.remainingWork() > 0; ticks++)
                heat += reactor.step(true, 1);
            while (reactor.residualWork() > 0) heat += reactor.step(true, 1);
            assertTrue(reactor.pendingSpent());
            assertEquals(NuclearReactorWork.Start.REJECTED, reactor.start(grade, 1, true));
            assertEquals(grade * NuclearReactorWork.WORK_PER_GRADE, heat);
            reactor = NuclearReactorWork.load(reactor.save());
            assertTrue(reactor.pendingSpent());
            reactor.acknowledgeSpent();
            assertEquals(0, reactor.step(true, 1));
            assertFalse(reactor.pendingSpent());
        }
    }

    @Test
    void runningSaveRestoresDisarmedAndCorruptSaveCannotAwardOutputs() {
        var active = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, active.start(1, 1, true));
        active.step(true, 1);
        var saved = active.save();
        assertEquals(NuclearReactorState.COOLDOWN, NuclearReactorWork.load(saved).state());
        saved.getCompoundOrEmpty("active_charge").putInt("remaining_work", NuclearReactorWork.WORK_PER_GRADE);
        var overBudget = NuclearReactorWork.load(saved);
        assertEquals(NuclearReactorState.FAILED, overBudget.state());
        assertEquals(0, overBudget.residualWork());
        saved.getCompoundOrEmpty("active_charge").putInt("remaining_work", Integer.MAX_VALUE);
        var corrupt = NuclearReactorWork.load(saved);
        assertEquals(NuclearReactorState.FAILED, corrupt.state());
        assertEquals(0, corrupt.remainingWork());
        assertEquals(0, corrupt.step(true, 1));
        assertFalse(corrupt.pendingSpent());
    }

    @Test
    void dryColdIsInertAndSustainedDryCooldownLatchesFailure() {
        var work = new NuclearReactorWork();
        assertEquals(0, work.step(true, 0));
        assertEquals(NuclearReactorWork.Start.REJECTED, work.start(3, 0, true));
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(3, 1, true));
        for (int i = 0; i < 60; i++) work.step(true, 1);
        work.step(true, 0);
        assertEquals(NuclearReactorState.COOLDOWN, work.state());
        for (int i = 0; i < 70; i++) work.step(true, 0);
        assertEquals(NuclearReactorState.FAILED, work.state());
        assertEquals(NuclearReactorWork.MAX_DAMAGE, work.damage());
        assertEquals(NuclearReactorState.FAILED, NuclearReactorWork.load(work.save()).state());
        assertEquals(NuclearReactorWork.Start.REJECTED, work.start(3, 1, true));
    }

    @Test
    void unavailableStatusDropsTelemetryInMemoryAndInItsCodec() {
        var snapshot = new NuclearReactorStatus(true, false, NuclearReactorState.COOLDOWN, 351, 490.0, 0.4, 32, 7);
        assertEquals(NuclearReactorStatus.unavailable(true, NuclearReactorState.COOLDOWN), snapshot);
        var encoded = NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, snapshot).getOrThrow();
        assertEquals(snapshot, NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
    }
}
