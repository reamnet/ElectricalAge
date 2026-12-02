package mods.eln.node.voxel;

import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.sixnode.electricalcable.UtilityCableDescriptor;
import mods.eln.sixnode.electricalcable.UtilityCableMaterial;
import mods.eln.sixnode.electricalcable.UtilityCables;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/** The native voxel part and route formats carry the existing utility spool's physical profile and paid stock. */
public final class AwgSharedProfileCase implements TestCase {
    @Override public String id() { return "awg_shared_cable_profile"; }

    @Override public void build(TestContext ctx) {
        var wires = UtilityCables.INSTANCE.getAll();
        var copper = wires.stream().filter(w -> w.parentItemDamage == 2200).findFirst().orElseThrow();
        var aluminum = wires.stream().filter(w -> w.getMaterial() == UtilityCableMaterial.ALUMINUM
            && w.getSizeLabel().equals("1000 kcmil") && w.getActsAsSingleConductor()
            && !w.getInsulated() && !w.getMelted()).findFirst().orElseThrow();
        exercise(ctx, copper, 0);
        exercise(ctx, aluminum, 2);
    }

    private static void exercise(TestContext ctx, UtilityCableDescriptor wire, int row) {
        int tier = CableSpec.UTILITY_TIER;
        var spec = CableSpec.utility(wire);
        var first = ctx.at(2, 1, row);
        var second = first.east();
        var a = new CablePart(tier, spec, 0, new int[]{0, 0, 8, 16, 0, 8});
        var b = new CablePart(tier, spec, 0, a.points);
        a.paid = 13;
        ctx.check("shared cable profile has the physical descriptor and material dimensions",
            a.descriptor() == wire && spec.squareMillimetres() == wire.getConductorAreaMm2()
                && spec.amps() == wire.getAmpacity() && spec.ohmsPerBlock() == wire.resistanceOhms(1, 20)
                && a.tierInfo().width() == Math.ceil(wire.render.width * 16)
                && a.tierInfo().height() == Math.ceil(wire.render.height * 16), wire.name);
        String refused = Laying.lay(ctx.level(), List.of(first, second), List.of(a, b), null);
        ctx.check("shared cable placement accepts the profile", refused == null, wire.name + ": " + refused);
        if (refused != null) return;
        ctx.after(5, () -> {
            var node = ctx.voxelAt(first);
            var conductor = node.conductorOf(a);
            ctx.check("shared network uses the material resistance and records the continuation",
                conductor != null && conductor.d == wire
                    && Math.abs(conductor.load.getRs() * 2 - spec.ohmsPerBlock()) < 1e-12
                    && a.joints.stream().anyMatch(j -> CableLinks.kind(j) == CableLinks.CONT), wire.name);
            var item = VoxelNode.partItem(a);
            ctx.check("paid stock returns the original spool and unpaid stock yields no item",
                item.is(wire.parentItem) && wire.getRemainingLengthMeters(item) == 13 / 16.0
                    && VoxelNode.partItem(b).isEmpty(), wire.name);
            ctx.check("shared cable renders the physical profile",
                !VoxelGeometry.of(List.of(a)).isEmpty(), wire.name);
            roundTrip(ctx, a);
        });
    }

    private static void roundTrip(TestContext ctx, CablePart part) {
        var tag = new net.minecraft.nbt.CompoundTag();
        part.write(tag);
        var saved = CablePart.read(tag);
        ctx.check("shared part save restores wire identity and exact paid voxels",
            saved != null && saved.sameCable(part) && saved.paid == part.paid
                && !saved.joints.isEmpty(), part.spec.utility().name);
        try {
            var bytes = new ByteArrayOutputStream();
            part.serialize(new DataOutputStream(bytes));
            var client = CablePart.deserialize(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));
            ctx.check("shared chunk packet restores the profile and its selection geometry",
                client.sameCable(part) && Arrays.equals(client.boxes().getFirst(), part.boxes().getFirst()),
                part.spec.utility().name);

            var end = new CableRouter.End(8, 0, 8, 0, -1);
            var plan = new RouteSync.PlanState(1, 0, 0, part.tier, part.spec, end, null, List.of(), true);
            var in = new DataInputStream(new ByteArrayInputStream(RouteSync.planBytes(plan)));
            in.readByte();
            ctx.check("shared client route plan restores the profile and endpoints",
                plan.equals(RouteSync.readPlan(in)), part.spec.utility().name);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override public void measure(TestContext ctx) {}
}
