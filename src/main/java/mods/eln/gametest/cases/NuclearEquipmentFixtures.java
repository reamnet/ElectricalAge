package mods.eln.gametest.cases;

import mods.eln.gametest.TestContext;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearReactorContent;
import mods.eln.nuclear.hazard.NuclearDosimeterItem;
import mods.eln.nuclear.hazard.NuclearHazardEquipment;
import mods.eln.nuclear.hazard.NuclearWasteBin;
import mods.eln.nuclear.hazard.NuclearWasteContents;
import mods.eln.nuclear.hazard.NuclearWasteLockerBlock;
import mods.eln.nuclear.hazard.NuclearWasteLockerContent;
import mods.eln.nuclear.hazard.NuclearWasteLockerEntity;
import mods.eln.nuclear.hazard.NuclearWasteMenu;
import mods.eln.nuclear.hazard.NuclearWasteSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

final class NuclearEquipmentFixtures {
    private NuclearEquipmentFixtures() {}

    static ItemStack spent(int count, String label) {
        var stack = NuclearReactorContent.SPENT_ASSEMBLY.toStack().copyWithCount(count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(label));
        return stack;
    }

    static void registrations(TestContext ctx) {
        var dosimeter = BuiltInRegistries.ITEM.getOptional(Identifier.parse("eln:nuclear_dosimeter")).orElseThrow();
        var vest = BuiltInRegistries.ITEM.getOptional(Identifier.parse("eln:nuclear_protective_vest")).orElseThrow();
        var id = Identifier.parse("eln:nuclear_waste_locker");
        var locker = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        var vestStack = new ItemStack(vest);
        var worn = vestStack.get(DataComponents.EQUIPPABLE);
        boolean wornMatches = worn != null && worn.slot() == EquipmentSlot.CHEST
            && worn.assetId().orElseThrow().identifier().equals(Identifier.parse("eln:nuclear_protective_vest"));
        ctx.check("qwen vest-equippable-properties",
            wornMatches && vestStack.getMaxStackSize() == 1
                && Items.LEATHER_LEGGINGS.getDefaultInstance().get(DataComponents.EQUIPPABLE).slot() != worn.slot(), "");
        ctx.check("qwen equipment-native-registration", dosimeter instanceof NuclearDosimeterItem
            && dosimeter == NuclearHazardEquipment.DOSIMETER.get() && vest == NuclearHazardEquipment.VEST.get()
            && wornMatches && locker != dosimeter && locker != vest, "");
        ctx.check("the native locker uses the same additive key in all four registries",
            locker == NuclearWasteLockerContent.ITEM.get() && BuiltInRegistries.BLOCK.getValue(id) == NuclearWasteLockerContent.BLOCK.get()
                && BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(id) == NuclearWasteLockerContent.ENTITY.get()
                && BuiltInRegistries.MENU.getValue(id) == NuclearWasteLockerContent.MENU.get(), "");
    }

    static void binAndTransactions(TestContext ctx) {
        var available = new AtomicBoolean(true);
        var changes = new AtomicInteger();
        var bin = new NuclearWasteBin(available::get, changes::incrementAndGet);
        var empty = new NuclearWasteBin(() -> false, () -> {});
        var stack = spent(2, "Committed test assembly");
        var fuel = NuclearContent.FUEL_ASSEMBLY.toStack();
        bin.restore(new NuclearWasteContents(stack));
        var snapshot = bin.contents().stack();
        snapshot.setCount(1);
        var slot = new NuclearWasteSlot(bin, 0, 0);
        var player = ctx.listener();
        boolean queried = bin.canPlaceItem(0, stack) && !bin.canPlaceItem(0, fuel)
            && !empty.canPlaceItem(0, stack) && ItemStack.matches(stack, bin.contents().stack())
            && snapshot.getCount() == 1 && changes.get() == 0;
        ctx.check("qwen waste-native-container", queried, "");

        boolean manual = slot.mayPlace(stack) == bin.canPlaceItem(0, stack) && slot.mayPlace(stack)
            && !slot.mayPlace(ItemStack.EMPTY) && !slot.mayPlace(fuel) && slot.mayPickup(player);
        available.set(false);
        ctx.check("qwen waste-native-slot", manual && !slot.mayPlace(stack) && !slot.mayPickup(player)
            && ItemStack.matches(stack, bin.contents().stack()), "");
        available.set(true);
        bin.restore(NuclearWasteContents.EMPTY);

        var cap = new WorldlyContainerWrapper(bin, Direction.UP);
        var resource = ItemResource.of(stack);
        var wrong = ItemResource.of(fuel);
        int max = stack.getMaxStackSize();
        boolean committed;
        try (var tx = Transaction.openRoot()) {
            committed = cap.insert(0, resource, 2, tx) == 2 && bin.transferring();
            tx.commit();
        }
        committed &= cap.getAmountAsLong(0) == 2 && changes.get() == 1 && !bin.transferring();
        boolean rolledIn;
        try (var tx = Transaction.openRoot()) {
            rolledIn = cap.insert(0, resource, 1, tx) == 1 && cap.getAmountAsLong(0) == 3;
        }
        rolledIn &= cap.getAmountAsLong(0) == 2 && changes.get() == 1;
        boolean rolledOut;
        try (var tx = Transaction.openRoot()) {
            rolledOut = cap.extract(0, resource, 1, tx) == 1 && cap.getAmountAsLong(0) == 1
                && ItemStack.matches(bin.contents().stack(), stack);
        }
        rolledOut &= cap.getAmountAsLong(0) == 2 && changes.get() == 1;

        var ops = ctx.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var encoded = NuclearWasteContents.CODEC.encodeStart(ops, bin.contents()).getOrThrow();
        var neighbor = new NuclearWasteBin(() -> true, () -> {});
        var other = spent(3, "Untouched neighbor assembly");
        neighbor.restore(new NuclearWasteContents(other));
        var reloaded = new NuclearWasteBin(() -> true, () -> {});
        reloaded.restore(NuclearWasteContents.CODEC.parse(ops, encoded).getOrThrow());
        var restored = new WorldlyContainerWrapper(reloaded, Direction.DOWN);
        boolean precise = ItemStack.matches(reloaded.contents().stack(), stack) && restored.getResource(0).matches(stack);
        try (var tx = Transaction.openRoot()) {
            precise &= restored.extract(0, resource, 64, tx) == 2;
            tx.commit();
        }
        ctx.check("qwen waste-save-after-rollback", rolledOut && precise && reloaded.isEmpty()
            && ItemStack.matches(bin.contents().stack(), stack)
            && ItemStack.matches(neighbor.contents().stack(), other), "");

        boolean full;
        try (var tx = Transaction.openRoot()) {
            full = cap.insert(0, wrong, 1, tx) == 0 && cap.getAmountAsLong(0) == 2
                && cap.insert(0, resource, max, tx) == max - 2 && cap.getAmountAsLong(0) == max
                && cap.insert(0, resource, 1, tx) == 0;
            tx.commit();
        }
        full &= cap.getAmountAsLong(0) == max && changes.get() == 2;
        available.set(false);
        ctx.check("qwen waste-automation-commit", committed && rolledIn && rolledOut && full
            && refuses(cap, resource) && cap.getAmountAsLong(0) == max && changes.get() == 2, "");
    }

    static boolean refuses(ResourceHandler<ItemResource> handler, ItemResource resource) {
        try (var tx = Transaction.openRoot()) {
            return handler.insert(0, resource, 1, tx) == 0 && handler.extract(0, resource, 1, tx) == 0;
        }
    }

    static void menu(TestContext ctx) {
        var player = ctx.listener();
        var bag = player.getInventory();
        var access = new AtomicBoolean(true);
        var bin = new NuclearWasteBin(access::get, () -> {});
        var slots = IntStream.range(0, 36).mapToObj(i -> new Slot(bag, i, 0, 0)).toList();
        var menu = new NuclearWasteMenu(null, 1, bin, new NuclearWasteSlot(bin, 0, 0), slots);
        player.containerMenu = menu;
        var sample = spent(2, "Manual test assembly");
        try {
            bag.setItem(0, sample.copy());
            boolean inserted = ItemStack.matches(menu.quickMoveStack(player, 1), sample)
                && bag.getItem(0).isEmpty() && ItemStack.matches(bin.contents().stack(), sample);
            boolean taken = ItemStack.matches(menu.quickMoveStack(player, 0), sample)
                && bin.isEmpty() && ItemStack.matches(bag.getItem(35), sample);
            bag.setItem(1, Items.STICK.getDefaultInstance());
            boolean wrong = menu.quickMoveStack(player, 2).isEmpty() && bin.isEmpty() && bag.getItem(1).is(Items.STICK);
            bin.restore(new NuclearWasteContents(sample.copyWithCount(sample.getMaxStackSize())));
            bag.setItem(0, sample.copy());
            boolean full = menu.quickMoveStack(player, 1).isEmpty() && bag.getItem(0).getCount() == 2
                && bin.getItem(0).getCount() == sample.getMaxStackSize();
            bin.restore(new NuclearWasteContents(sample));
            access.set(false);
            boolean stale = menu.quickMoveStack(player, 0).isEmpty() && menu.quickMoveStack(player, 1).isEmpty()
                && ItemStack.matches(bin.contents().stack(), sample) && bag.getItem(0).getCount() == 2;
            ctx.check("qwen waste-menu-transfer", inserted && taken && wrong && full && stale && menu.slots.size() == 37, "");
        } finally {
            player.containerMenu = player.inventoryMenu;
            bag.clearContent();
        }
    }

    static void locker(TestContext ctx, BlockPos pos) {
        var world = ctx.level();
        var player = ctx.listener();
        var peer = ctx.listener();
        var state = NuclearWasteLockerContent.BLOCK.get().defaultBlockState();
        var sample = spent(2, "Saved locker assembly");
        var resource = ItemResource.of(sample);
        try {
            var facings = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
            for (int i = 0; i < facings.size(); i++) {
                var facing = facings.get(i);
                var floor = pos.below();
                ctx.floor(floor);
                player.setYRot(i * 90);
                player.setPos(Vec3.atCenterOf(pos).relative(facing, 2));
                var item = NuclearWasteLockerContent.ITEM.toStack();
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                var hit = new BlockHitResult(Vec3.atCenterOf(floor).relative(Direction.UP, .5), Direction.UP, floor, false);
                boolean placed = item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction();
                var placedState = world.getBlockState(pos);
                var tip = Vec3.atCenterOf(pos).relative(facing, 7.5 / 16);
                var edge = new BlockHitResult(tip, facing, pos, false);
                var outline = placedState.getShape(world, pos, CollisionContext.empty()).bounds().move(pos);
                var hull = placedState.getCollisionShape(world, pos, CollisionContext.empty()).bounds().move(pos);
                ctx.check("locker placement and front latch face " + facing, placed
                    && placedState.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing
                    && NuclearWasteLockerBlock.hitsLatch(placedState, edge)
                    && !NuclearWasteLockerBlock.hitsLatch(placedState, edge.withDirection(facing.getOpposite()))
                    && !NuclearWasteLockerBlock.hitsLatch(placedState, new BlockHitResult(tip.add(0, .3, 0), facing, pos, false))
                    && outline.inflate(1e-6).contains(tip) && !hull.inflate(1e-6).contains(tip), "");
                world.removeBlock(pos, false);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            world.setBlock(pos, state, Block.UPDATE_ALL);
            var locker = (NuclearWasteLockerEntity) world.getBlockEntity(pos);
            var cap = Objects.requireNonNull(world.getCapability(Capabilities.Item.BLOCK, pos, Direction.UP));
            ctx.check("all six faces expose the locker item capability", List.of(Direction.values()).stream()
                .allMatch(side -> world.getCapability(Capabilities.Item.BLOCK, pos, side) != null), "");
            player.setPos(Vec3.atCenterOf(pos).relative(Direction.WEST, 2));
            peer.setPos(Vec3.atCenterOf(pos).relative(Direction.WEST, 2));
            var menu = Objects.requireNonNull(locker.createMenu(2, player.getInventory(), player));
            var second = Objects.requireNonNull(locker.createMenu(3, peer.getInventory(), peer));
            player.containerMenu = menu;
            peer.containerMenu = second;
            player.getInventory().setItem(9, sample.copy());
            boolean arbitrated;
            try (var tx = Transaction.openRoot()) {
                arbitrated = cap.insert(0, resource, 2, tx) == 2
                    && menu.quickMoveStack(player, 1).isEmpty();
                second.clicked(0, 0, ContainerInput.PICKUP, peer);
                arbitrated &= second.getCarried().isEmpty() && player.getInventory().getItem(9).getCount() == 2;
                tx.commit();
            }
            var different = spent(1, "Incompatible test assembly");
            player.getInventory().setItem(9, different);
            arbitrated &= menu.quickMoveStack(player, 1).isEmpty() && ItemStack.matches(locker.bin().contents().stack(), sample);
            player.setPos(Vec3.atCenterOf(pos).relative(Direction.WEST, 20));
            arbitrated &= !menu.stillValid(player) && menu.quickMoveStack(player, 0).isEmpty();
            player.setPos(Vec3.atCenterOf(pos).relative(Direction.WEST, 2));
            player.containerMenu = player.inventoryMenu;
            arbitrated &= menu.quickMoveStack(player, 0).isEmpty();
            ctx.check("locker clicks, shift-clicks and a sided transaction share the same chamber", arbitrated, "");

            var saved = locker.saveWithFullMetadata(world.registryAccess());
            world.removeBlockEntity(pos);
            boolean noDrops = drops(ctx, pos).isEmpty();
            var fresh = (NuclearWasteLockerEntity) BlockEntity.loadStatic(pos, state, saved, world.registryAccess());
            world.setBlockEntity(Objects.requireNonNull(fresh));
            boolean restored = !locker.bin().available() && fresh.bin().available() && !second.stillValid(peer)
                && ItemStack.matches(fresh.bin().contents().stack(), sample) && refuses(cap, resource)
                && cap.getResource(0).isEmpty() && cap.getAmountAsLong(0) == 0
                && fresh.bin().canPlaceItem(0, sample) && !fresh.bin().canPlaceItem(0, NuclearContent.FUEL_ASSEMBLY.toStack())
                && world.getCapability(Capabilities.Item.BLOCK, pos, Direction.UP) != null;
            world.removeBlock(pos, false);
            var released = drops(ctx, pos);
            boolean once = released.size() == 1 && ItemStack.matches(released.getFirst().getItem(), sample);
            world.setBlock(pos, state, Block.UPDATE_ALL);
            var empty = (NuclearWasteLockerEntity) world.getBlockEntity(pos);
            ctx.check("qwen locker-native-entity", restored && empty.bin().isEmpty() && empty != fresh && !fresh.bin().available(), "");
            world.removeBlock(pos, false);
            ctx.check("qwen locker-break-release", noDrops && once && drops(ctx, pos).size() == 1, "");

            released.forEach(ItemEntity::discard);
            world.setBlock(pos, state, Block.UPDATE_ALL);
            var normal = (NuclearWasteLockerEntity) world.getBlockEntity(pos);
            normal.bin().restore(new NuclearWasteContents(sample));
            world.destroyBlock(pos, true, null);
            var loot = world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1));
            ctx.check("ordinary destruction drops the locker and its exact contents once",
                loot.stream().filter(e -> e.getItem().is(NuclearWasteLockerContent.ITEM.get())).mapToInt(e -> e.getItem().getCount()).sum() == 1
                    && loot.stream().filter(e -> ItemStack.matches(e.getItem(), sample)).count() == 1, loot.toString());
        } finally {
            world.removeBlock(pos, false);
            world.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).stream()
                .filter(e -> e.getItem().is(NuclearReactorContent.SPENT_ASSEMBLY.get())
                    || e.getItem().is(NuclearWasteLockerContent.ITEM.get())).forEach(ItemEntity::discard);
            for (var viewer : List.of(player, peer)) {
                viewer.containerMenu = viewer.inventoryMenu;
                viewer.getInventory().clearContent();
            }
        }
    }

    private static List<ItemEntity> drops(TestContext ctx, BlockPos pos) {
        return ctx.level().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1),
            e -> e.getItem().is(NuclearReactorContent.SPENT_ASSEMBLY.get()));
    }
}
