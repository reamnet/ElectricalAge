package mods.eln.nuclear;

import com.mojang.authlib.GameProfile;
import mods.eln.fluid.FluidWorld;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.gametest.cases.TransportTestPlayer;
import mods.eln.node.voxel.PipePart;
import mods.eln.node.voxel.ValvePart;
import mods.eln.sim.fluid.FluidDevice;
import mods.eln.sim.fluid.EaUnits;
import mods.eln.sim.fluid.FluidNode;
import mods.eln.node.voxel.PipeKitItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

final class NuclearFluidCases implements TestCase {
    private final FluidDevice[] fixtures = new FluidDevice[2];
    private final FluidNode[] sources = new FluidNode[2], sinks = new FluidNode[2];
    private final ValvePart[] valves = new ValvePart[2];
    private double totalWater;

    @Override public String id() { return "nuclear_fluid_module_native_valves"; }
    @Override public int width() { return 9; }
    @Override public int height() { return 7; }
    @Override public int depth() { return 7; }
    @Override public int floorDepth() { return 7; }
    @Override public int ticks() { return 100; }

    @Override public void build(TestContext ctx) {
        var world = ctx.level();
        var actor = ctx.listener();
        var outsider = new TransportTestPlayer(world, new GameProfile(UUID.randomUUID(), "fluid-visitor"));
        var at = ctx.at(3, 1, 2);
        var second = ctx.at(3, 1, 4);
        var entry = install(ctx, actor, at);
        var spare = install(ctx, actor, second);
        actor.setPos(Vec3.atBottomCenterOf(at.north()));
        outsider.setPos(actor.position());
        for (int i = 0; i < 2; i++) {
            var pipe = ctx.at(5, 1, 2 + i * 2);
            String error = PipeKitItem.place(world, pipe, new PipePart(1, new int[] {0, 8, 8, 8, 8, 8, 16, 8, 8}), null);
            ctx.check("native valve pipe installed", error == null, String.valueOf(error));
            var voxel = ctx.voxelByEntity(pipe);
            voxel.addValve(8, 8, 8, ValvePart.THROTTLE);
            valves[i] = voxel.parts.stream().filter(ValvePart.class::isInstance).map(ValvePart.class::cast).findFirst().orElseThrow();
            sources[i] = new FluidNode(.1, pipe.getY(), 1, false).fill(i == 0 ? 60 : 0,
                i == 0 ? 6e5 : 1e5, i == 0 ? 293.15 : 450);
            if (i == 1) EaUnits.addWater(sources[i], .2, 450, true);
            sinks[i] = FluidNode.air(.1, pipe.getY(), 1);
            double portK = 2 * PipePart.K_PER_BLOCK[1];
            var connections = List.of(new FluidDevice.FluidPort(sources[i], pipe.west().asLong(), 5, .5, portK),
                new FluidDevice.FluidPort(sinks[i], pipe.east().asLong(), 4, .5, portK));
            fixtures[i] = new FluidDevice() {
                @Override public Object fluidLevel() { return voxel.fluidLevel(); }
                @Override public long fluidPos() { return pipe.asLong(); }
                @Override public List<FluidPort> fluidPorts() { return connections; }
            };
            FluidWorld.add(fixtures[i]);
            var role = NuclearFluidModule.ROLES.get(i);
            ctx.check("owner links exact valve while bystander is refused",
                entry.pairValve(outsider, role, pipe, null) == NuclearCommandFeedback.UNAUTHORIZED
                    && entry.pairValve(actor, role, pipe, null) == NuclearCommandFeedback.ACCEPTED, "");
        }
        var address = NuclearFluidModule.capture(actor, at);
        ctx.check("modules have independent identities and equipment",
            address != null && !address.equals(NuclearFluidModule.capture(actor, second))
                && spare.sample(world, null).inlet().status() == NuclearEquipmentLinks.Status.UNLINKED, "");
        ctx.after(4, () -> totalWater = water(ctx));
        ctx.after(12, () -> exercise(ctx, actor, outsider, at, entry, address, 33));
    }

    private void exercise(TestContext ctx, ServerPlayer actor, ServerPlayer outsider, BlockPos at,
                          NuclearFluidModule entry, NuclearReactorBinding address, int wait) {
        var reading = NuclearScadaTelemetry.readFluidModule(actor, at, address);
        boolean flowing = reading != null && reading.inletGramsPerSecond() > 0 && reading.outletGramsPerSecond() > 0;
        if (!flowing && wait > 0) {
            ctx.after(1, () -> exercise(ctx, actor, outsider, at, entry, address, wait - 1));
            return;
        }
        ctx.check("SCADA reads actual water and steam rates from two native valve edges",
            flowing && reading.inletPosition() == 100 && reading.outletPosition() == 100 && reading.mode().equals("Local")
                && reading.inletAvailable() && reading.outletConnected(), String.valueOf(reading));
        ctx.check("bystander cannot collect or read private module telemetry",
            NuclearFluidModule.capture(outsider, at) == null
                && NuclearScadaTelemetry.readFluidModule(outsider, at, address) == null, "");
        int inletFlow = reading == null ? 0 : reading.inletGramsPerSecond();
        ctx.check("partial command reaches just the actual inlet valve",
            entry.command(actor, null, 37) == NuclearCommandFeedback.ACCEPTED
                && valves[0].opening() == .37 && valves[1].opening() == 1, "");
        var world = ctx.level();
        ctx.after(11, () -> {
            var data = entry.sample(world, null);
            ctx.check("requested opening and independently measured flow follow the partial inlet",
                data.inlet().requested() == 37 && data.inlet().actual() == 37 && data.inlet().gramsPerSecond() > 0
                    && data.inlet().gramsPerSecond() < inletFlow && data.outlet().actual() == 100, data.toString());
            var hit = new BlockHitResult(new Vec3(at.getX() + .29, at.getY() + .30, at.getZ() + .125), Direction.NORTH, at, false);
            ctx.check("front right-hand physical switch controls the steam valve", NuclearFluidModuleBlock.switchAt(world.getBlockState(at), hit) == 1, "");
            world.getBlockState(at).useWithoutItem(world, actor, hit);
            ctx.check("steam closes while partial inlet stays open", valves[1].opening() == 0 && valves[0].opening() == .37, "");
        });
        ctx.after(24, () -> {
            var data = entry.sample(world, null);
            ctx.check("closed valve has zero measured flow and preserves its requested open setting",
                data.outlet().gramsPerSecond() == 0 && data.outlet().requested() == 0 && data.outlet().setting() == 100, data.toString());
            double delta = water(ctx) - totalWater;
            ctx.check("native closed fluid circuit conserves water across valve commands", Math.abs(delta) < 1e-6, Double.toString(delta));
            ctx.check("Local and Remote selection is authorized", entry.command(outsider, null, NuclearFluidModule.REMOTE_MODE)
                == NuclearCommandFeedback.UNAUTHORIZED && entry.command(actor, null, NuclearFluidModule.REMOTE_MODE)
                == NuclearCommandFeedback.ACCEPTED, "");
        });
        ctx.after(36, () -> {
            ctx.check("local attempt cannot move a Remote-selected valve", entry.command(actor, null, 85) == NuclearCommandFeedback.FLUID_REMOTE
                && valves[0].opening() == .37, "");
            var saved = entry.saveWithFullMetadata(world.registryAccess());
            world.removeBlockEntity(at);
            var loaded = (NuclearFluidModule) BlockEntity.loadStatic(at, world.getBlockState(at), saved, world.registryAccess());
            world.setBlockEntity(loaded);
            var restored = loaded.sample(world, null);
            ctx.check("native reload restores mode and settings, without re-commanding either valve",
                restored.remote() && restored.inlet().requested() == 37 && restored.inlet().actual() == 37
                    && restored.outlet().gramsPerSecond() == 0 && address.equals(NuclearFluidModule.capture(actor, at)), restored.toString());
            ctx.check("server telemetry framing preserves the full authoritative selected snapshot",
                restored.equals(NuclearFluidModule.Readings.read(restored.write())), "");
        });
    }

    private static NuclearFluidModule install(TestContext ctx, ServerPlayer owner, BlockPos pos) {
        ctx.level().setBlockAndUpdate(pos, NuclearFluidModuleBlock.BLOCK.get().defaultBlockState());
        var module = (NuclearFluidModule) ctx.level().getBlockEntity(pos);
        module.install(owner.getUUID());
        return module;
    }

    private double water(TestContext ctx) {
        double total = 0;
        for (int i = 0; i < 2; i++) {
            var network = FluidWorld.networkOf(sources[i]);
            ctx.check("both test vessels are in the same sealed native circuit",
                network != null && network == FluidWorld.networkOf(sinks[i]) && network.nodes.stream().noneMatch(node -> node.fixed), "");
            if (network != null) total += network.nodes.stream().mapToDouble(node -> node.mWater).sum();
        }
        return total;
    }

    @Override public void measure(TestContext ctx) {
        for (var fixture : fixtures) if (fixture != null) FluidWorld.remove(fixture);
    }
}
