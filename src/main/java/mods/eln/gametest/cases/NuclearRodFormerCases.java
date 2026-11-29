package mods.eln.gametest.cases;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import mods.eln.Eln;
import mods.eln.ElnConfig;
import mods.eln.cable.CableTerminals;
import mods.eln.compat.JeiPages;
import mods.eln.gametest.Reload;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.misc.Direction;
import mods.eln.misc.LRDU;
import mods.eln.node.NodeMenus;
import mods.eln.node.six.SixNodeElement;
import mods.eln.node.transparent.MachineSwitch;
import mods.eln.node.transparent.ModelHitbox;
import mods.eln.node.transparent.TransparentNode;
import mods.eln.node.transparent.TransparentNodeElement;
import mods.eln.nuclear.CentrifugeElement;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearGrade;
import mods.eln.nuclear.RodFormerDescriptor;
import mods.eln.nuclear.RodFormerDisplay;
import mods.eln.nuclear.RodFormerElement;
import mods.eln.registry.ElnRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import static mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT;

/** The hosted machine, native transfer transactions and both server-side presentation contracts. */
public final class NuclearRodFormerCases {
    private NuclearRodFormerCases() {
    }

    public static void addTo(List<TestCase> cases) {
        cases.add(new PoweredFormer());
        cases.add(new ProcessingPages());
        cases.add(new MachinePresentation(Direction.ZN, 0));
        cases.add(new MachinePresentation(Direction.XP, 90));
        cases.add(new MachinePresentation(Direction.ZP, 180));
        cases.add(new MachinePresentation(Direction.XN, 270));
    }

    private record MachinePresentation(Direction front, float yaw) implements TestCase {
        @Override public String id() { return "nuclear_machine_presentation_" + front.name().toLowerCase(Locale.ROOT); }
        @Override public int width() { return 13; }
        @Override public int ticks() { return 100; }

        @Override
        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            for (int x : new int[]{3, 9}) {
                boolean former = x == 3;
                BlockPos pos = ctx.at(x, 1, 1);
                layout.used.add(pos);
                int id = former ? RodFormerDescriptor.ID : 8300;
                var machine = Objects.requireNonNull(ctx.placeByPlayer(id, pos, yaw));
                ctx.check("machine placed toward " + front, machine.front == front, machine.front.toString());
                checkGeometry(ctx, machine, pos, former);
                boolean useLeft = former == (front == Direction.ZN || front == Direction.XP);
                layout.feed(pos, useLeft ? front.left() : front.right(), 8 + (32 << 6), Eln.MVU);
                if (former) machine.getInventory().setItem(BLANK_SLOT, NuclearContent.ROD_BLANK.toStack());
                int feedSlot = former ? CONCENTRATE_SLOT : 0;
                machine.getInventory().setItem(feedSlot, NuclearContent.CONCENTRATE.toStack());
            }
        }

        private void checkGeometry(TestContext ctx, TransparentNodeElement machine, BlockPos pos, boolean former) {
            var descriptor = machine.transparentNodeDescriptor;
            String name = descriptor.name;
            var state = ctx.level().getBlockState(pos);
            var outline = state.getShape(ctx.level(), pos);
            var collision = state.getCollisionShape(ctx.level(), pos);
            ctx.check(name + " uses the authored single-cell collision and selection envelope",
                outline.bounds().maxY < 1 && collision.bounds().maxY < 1 && descriptor.hasItemDraw(),
                "outline=" + outline.bounds() + ", collision=" + collision.bounds());

            for (int flank : new int[]{-1, 1}) {
                double y = CableTerminals.CONDUCTOR_HEIGHT_PX / 16;
                Vec3 from = point(pos, .5, y, .5 + flank);
                Vec3 to = point(pos, .5, y, .5);
                Vec3 terminal = point(pos, .5, y, .5 + flank * .5);
                var hit = outline.clip(from, to, pos);
                var bump = collision.clip(from, to, pos);
                ctx.check(name + " terminal collision and selection reach the cable face " + flank,
                    hit != null && bump != null && hit.getLocation().distanceToSqr(terminal) < 1e-12
                        && bump.getLocation().distanceToSqr(terminal) < 1e-12, "");
            }
            for (Direction face : Direction.values()) {
                boolean power = face == front.left() || face == front.right();
                ctx.check(name + " floor-lug height and native electrical mask on " + face,
                    descriptor.cableTerminals.heightAt(front, face) == (power ? CableTerminals.CONDUCTOR_HEIGHT_PX : 0)
                        && (machine.getConnectionMask(face, LRDU.Down) != 0) == power, "");
            }

            double switchY = (former ? 7 : 4.95) / 16;
            double switchZ = (former ? 8 : 8.7) / 16;
            var hit = outline.clip(point(pos, -.5, switchY, switchZ), point(pos, .5, switchY, switchZ), pos);
            var player = ctx.player();
            ctx.check(name + " housing click leaves the switch alone",
                !player.isShiftKeyDown() && !machine.onBlockActivated(player, front, .5f, .5f, .5f), "");
            ctx.check(name + " switch is reachable through native selection", hit != null, "");
            if (hit != null) {
                Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
                for (boolean on : new boolean[]{false, true}) {
                    boolean clicked = machine.onBlockActivated(player, front, (float) local.x, (float) local.y, (float) local.z);
                    var tag = new CompoundTag();
                    machine.writeToNBT(tag);
                    ctx.check(name + " lever click sets the saved switch to " + on,
                        clicked && tag.getBooleanOr(MachineSwitch.NBT, true) == on, "");
                }
            }
        }

        private Vec3 point(BlockPos pos, double x, double y, double z) {
            double[] rotated = ModelHitbox.turnedPoint(x - .5, y - .5, z - .5, front);
            return Vec3.atCenterOf(pos).add(rotated[0], rotated[1], rotated[2]);
        }

        @Override
        public void measure(TestContext ctx) {
            for (int x : new int[]{3, 9}) {
                var node = (TransparentNode) ctx.nodeAt(ctx.at(x, 1, 1));
                var device = node.element;
                double joules = device instanceof RodFormerElement former
                    ? former.machine.joulesTaken() : ((CentrifugeElement) device).machine.joulesTaken();
                ctx.check(device.transparentNodeDescriptor.name + " draws through its connected floor cable",
                    joules > 0, "paid=" + joules);
            }
        }
    }

    private static final class PoweredFormer implements TestCase {
        private RodFormerElement former;
        private SixNodeElement source;
        private BlockPos pos;
        private ItemStack concentrate;
        private double bookedBeforeReload;
        private double progressBeforeReload;

        public String id() { return "nuclear_powered_rod_former"; }
        public int width() { return 6; }
        public int ticks() { return 1750; }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            pos = ctx.at(2, 1, 1);
            former = (RodFormerElement) layout.device(RodFormerDescriptor.ID, 2, 1);
            source = layout.feed(pos, former.front.right(), 8 + (32 << 6), 0)[0];
            concentrate = NuclearContent.CONCENTRATE.toStack();
            concentrate.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);

            var blank = NuclearContent.ROD_BLANK.toStack();
            var menu = NodeMenus.menu(1, ctx.player(), former.node, former.front);
            ctx.check("rod former menu uses the registered descriptor and three slot rules",
                menu != null && menu.descriptorId == RodFormerDescriptor.ID
                    && menu.getSlot(BLANK_SLOT).mayPlace(blank) && !menu.getSlot(BLANK_SLOT).mayPlace(concentrate)
                    && menu.getSlot(CONCENTRATE_SLOT).mayPlace(concentrate) && !menu.getSlot(CONCENTRATE_SLOT).mayPlace(blank)
                    && !menu.getSlot(OUTPUT_SLOT).mayPlace(NuclearContent.FUEL_ROD.toStack()), "");

            var cap = ItemCapabilityCases.cap(ctx, pos, net.minecraft.core.Direction.UP);
            ctx.check("aborted automation stages but rolls back the blank",
                ItemCapabilityCases.insert(cap, blank, false) == 1 && former.getInventory().getItem(BLANK_SLOT).isEmpty(), "");
            ctx.check("native item transfer accepts both inputs but refuses output insertion and input extraction",
                ItemCapabilityCases.insert(cap, blank, true) == 1 && ItemCapabilityCases.insert(cap, concentrate, true) == 1
                    && ItemCapabilityCases.insert(cap, NuclearContent.FUEL_ROD.toStack(), true) == 0
                    && ItemCapabilityCases.extract(cap, blank) == 0 && ItemCapabilityCases.extract(cap, concentrate) == 0, "");

            for (Direction face : Direction.values()) {
                boolean powerFace = face == former.front.left() || face == former.front.right();
                for (LRDU pin : LRDU.values()) {
                    ctx.check("rod former cable mask " + face + "/" + pin,
                        (former.getConnectionMask(face, pin) != 0) == powerFace
                            && (former.getElectricalLoad(face, pin) != null) == powerFace, "");
                }
            }

            ctx.after(120, () -> {
                ctx.check("a rod former with both inputs waits for real delivered energy",
                    former.display().state() == RodFormerDisplay.State.WAITING_FOR_POWER
                        && former.machine.joulesTaken() == 0 && inputsPresent(), former.display().toString());
                ctx.setVolts(source, Eln.MVU);
            });
            ctx.after(500, () -> pauseAndReload(ctx));
            ctx.after(640, () -> {
                ctx.check("disabled rod former retains its paid fraction without drawing work energy",
                    former.display().state() == RodFormerDisplay.State.OFF
                        && former.display().progress() == progressBeforeReload && former.machine.joulesTaken() == 0
                        && inputsPresent(), former.display().toString());
                former.getInventory().setItem(OUTPUT_SLOT, new ItemStack(Items.STONE));
                toggle(ctx);
            });
            ctx.after(710, () -> {
                ctx.check("an incompatible output stalls a powered rod former",
                    former.display().state() == RodFormerDisplay.State.BLOCKED
                        && former.display().progress() == progressBeforeReload && former.machine.joulesTaken() == 0
                        && inputsPresent(), former.display().toString());
                former.getInventory().setItem(OUTPUT_SLOT, ItemStack.EMPTY);
            });
        }

        private void pauseAndReload(TestContext ctx) {
            var snapshot = former.display();
            ctx.check("rod former reports running after drawing EA work energy",
                snapshot.state() == RodFormerDisplay.State.WORKING && snapshot.watts() > 0
                    && snapshot.progress() > 0 && snapshot.progress() < 1 && inputsPresent(), snapshot.toString());
            try {
                var decoded = RodFormerDisplay.read(ctx.stream(snapshot::write));
                ctx.check("rod former publication round trips its state, work and draw", decoded.equals(snapshot), decoded.toString());
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            bookedBeforeReload = former.machine.joulesTaken();
            progressBeforeReload = snapshot.progress();
            toggle(ctx);
            try {
                var restored = Reload.node(ctx.level(), pos);
                former = (RodFormerElement) ((TransparentNode) restored.fresh).element;
                ctx.check("rod former restores its switch, both inputs and paid work",
                    former.display().state() == RodFormerDisplay.State.OFF
                        && former.display().progress() == progressBeforeReload && inputsPresent()
                        && former.getInventory().getItem(OUTPUT_SLOT).isEmpty(), former.display().toString());
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private void toggle(TestContext ctx) {
            var player = ctx.player();
            boolean wasSneaking = player.isShiftKeyDown();
            player.setShiftKeyDown(true);
            try {
                ctx.check("rod former accepts the standard machine-switch action",
                    former.onBlockActivated(player, former.front, .5f, .5f, .5f), "");
            } finally {
                player.setShiftKeyDown(wasSneaking);
            }
        }

        private boolean inputsPresent() {
            return ItemStack.matches(former.getInventory().getItem(BLANK_SLOT), NuclearContent.ROD_BLANK.toStack())
                && ItemStack.matches(former.getInventory().getItem(CONCENTRATE_SLOT), concentrate);
        }

        public void measure(TestContext ctx) {
            var inventory = former.getInventory();
            var output = inventory.getItem(OUTPUT_SLOT).copy();
            double total = bookedBeforeReload + former.machine.joulesTaken();
            ctx.check("paid rod forming uses exactly one operation's EA energy",
                Math.abs(total - ElnConfig.rodFormerJoules()) < 1e-6, "paid=" + total);
            ctx.check("live powered former consumes one blank and concentrate and makes one grade-3 rod",
                inventory.getItem(BLANK_SLOT).isEmpty() && inventory.getItem(CONCENTRATE_SLOT).isEmpty()
                    && output.is(NuclearContent.FUEL_ROD.get()) && output.getCount() == 1
                    && NuclearGrade.read(output).orElse(0) == NuclearGrade.MAX, output.toString());
            var cap = ItemCapabilityCases.cap(ctx, pos, net.minecraft.core.Direction.DOWN);
            ctx.check("native transfer extracts the graded product exactly once",
                ItemCapabilityCases.extract(cap, output) == 1 && ItemCapabilityCases.extract(cap, output) == 0
                    && inventory.getItem(OUTPUT_SLOT).isEmpty(), "");
            var id = Identifier.fromNamespaceAndPath("eln", "nuclear_rod_former");
            ctx.check("rod former item and block share the registered 8301 descriptor",
                BuiltInRegistries.ITEM.getValue(id) == former.transparentNodeDescriptor.parentItem
                    && ctx.level().getBlockState(pos).is(BuiltInRegistries.BLOCK.getValue(id))
                    && ElnRegistry.nameOf("eln:transparent_node", RodFormerDescriptor.ID).equals(id.getPath()), id.toString());
        }
    }

    private static final class ProcessingPages implements TestCase {
        public String id() { return "nuclear_rod_former_jei"; }
        public int ticks() { return 1; }
        public void build(TestContext ctx) { }

        public void measure(TestContext ctx) {
            var rows = JeiPages.nuclearSteps();
            int centrifugeRows = NuclearGrade.MAX - NuclearGrade.BASE;
            ctx.check("JEI shows both centrifuge upgrades and all three rod-forming grades", rows.size() == 5, rows.toString());
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var row = rows.get(centrifugeRows + grade - NuclearGrade.BASE);
                var blank = row.in().get(BLANK_SLOT).items().getFirst();
                var concentrate = row.in().get(CONCENTRATE_SLOT).items().getFirst();
                var result = row.out().getFirst().items().getFirst();
                ctx.check("JEI rod forming shows both ingredients, grade " + grade + " and current cost",
                    row.machine().is(BuiltInRegistries.ITEM.getValue(Identifier.parse("eln:nuclear_rod_former")))
                        && blank.is(NuclearContent.ROD_BLANK.get()) && blank.getCount() == 1
                        && concentrate.is(NuclearContent.CONCENTRATE.get()) && concentrate.getCount() == 1
                        && NuclearGrade.read(concentrate).orElse(0) == grade
                        && result.is(NuclearContent.FUEL_ROD.get()) && result.getCount() == 1
                        && NuclearGrade.read(result).orElse(0) == grade
                        && row.kJ() == ElnConfig.rodFormerJoules() / 1000, row.toString());
            }
        }
    }
}
