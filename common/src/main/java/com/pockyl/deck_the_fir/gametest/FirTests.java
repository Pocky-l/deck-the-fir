package com.pockyl.deck_the_fir.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.station.FirLogic;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.Decor;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeBlock;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.deck_the_fir.tree.FirTreeItem;
import com.pockyl.deck_the_fir.tree.TreePart;

import java.util.List;

/** The mod's game tests, shared by both loaders; each loader lists them in its own holder. */
public final class FirTests {
    private static final BlockPos FLOOR = new BlockPos(0, 0, 0);
    private static final BlockPos BASE = FLOOR.above();

    private FirTests() {
    }

    /** The mod loads, and its own ornaments are what they look like: glass baubles chime, the star tops the tree and shines. */
    public static void modLoads(GameTestHelper helper) {
        helper.assertTrue(ModContent.BAUBLES.size() == 16, "Baubles: " + ModContent.BAUBLES.size());
        for (net.minecraft.world.item.Item bauble : ModContent.BAUBLES) {
            ItemStack stack = new ItemStack(bauble);
            helper.assertTrue(com.pockyl.deck_the_fir.tree.OrnamentKind.chimes(stack), bauble + " does not chime");
            helper.assertTrue(com.pockyl.deck_the_fir.tree.OrnamentKind.weight(stack) == com.pockyl.deck_the_fir.tree.OrnamentKind.Weight.LIGHT,
                    bauble + " is not light");
        }
        ItemStack star = new ItemStack(ModContent.STAR_TOPPER);
        helper.assertTrue(com.pockyl.deck_the_fir.tree.OrnamentKind.isStar(star) && com.pockyl.deck_the_fir.tree.OrnamentKind.glows(star),
                "The star topper is no shining star");
        helper.succeed();
    }

    /** Places a tree from {@code stack} on a stone floor, the placer looking north. */
    private static FirTreeBlockEntity place(GameTestHelper helper, ItemStack stack) {
        helper.setBlock(FLOOR, Blocks.STONE);
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setYRot(180.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = helper.absolutePos(FLOOR);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0.0, 0.5, 0.0), Direction.UP, floor, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        if (!(helper.getBlockEntity(BASE) instanceof FirTreeBlockEntity tree)) {
            throw new AssertionError("No tree stands on the floor");
        }
        return tree;
    }

    /** The first limb of the lowest tier: every tree has it. */
    private static String firstHook() {
        return "0_0";
    }

    /** A placed tree is three blocks high, faces its placer, and every block knows its part. */
    public static void treeStandsThreeHigh(GameTestHelper helper) {
        place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        TreePart[] parts = TreePart.values();
        for (int up = 0; up < 3; up++) {
            BlockState state = helper.getBlockState(BASE.above(up));
            helper.assertTrue(state.is(ModContent.FIR_TREE), "Block " + up + " of the tree is missing");
            helper.assertTrue(state.getValue(FirTreeBlock.PART) == parts[up], "Block " + up + " is " + state.getValue(FirTreeBlock.PART));
            helper.assertTrue(state.getValue(FirTreeBlock.FACING) == Direction.SOUTH, "The tree faces " + state.getValue(FirTreeBlock.FACING));
        }
        helper.assertTrue(helper.getBlockEntity(BASE) instanceof FirTreeBlockEntity tree && tree.model().hooks().size() > 40,
                "The tree has too few hooks");
        helper.succeed();
    }

    /** A hook holds one item: a stack hangs one of it, and a taken hook refuses another. */
    public static void oneItemPerHook(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        String hook = firstHook();
        helper.assertTrue(tree.hang(hook, new ItemStack(Items.APPLE, 5), null), "The free hook refused an apple");
        helper.assertTrue(tree.ornaments().get(hook).getCount() == 1, "The hook holds " + tree.ornaments().get(hook).getCount());
        helper.assertFalse(tree.hang(hook, new ItemStack(Items.GOLD_NUGGET), null), "A taken hook took a second item");
        helper.assertFalse(tree.hang("no_such_hook", new ItemStack(Items.GOLD_NUGGET), null), "An unknown hook took an item");
        helper.assertTrue(tree.take(hook, null).is(Items.APPLE), "Taking gave back something else");
        helper.assertTrue(tree.ornaments().isEmpty(), "The hook is still taken");
        helper.succeed();
    }

    /** Breaking any block of a decorated tree drops it once, ornaments and all, and placing it hangs them back. */
    public static void dropKeepsOrnaments(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        tree.hang(firstHook(), new ItemStack(Items.TORCH), null);
        tree.hang("top", new ItemStack(Items.NETHER_STAR), null);
        helper.getLevel().destroyBlock(helper.absolutePos(BASE.above(2)), true);
        helper.assertBlockNotPresent(ModContent.FIR_TREE, BASE);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BASE)).inflate(3.0));
        List<ItemEntity> trees = drops.stream().filter(drop -> drop.getItem().is(ModContent.FIR_TREE_ITEM)).toList();
        helper.assertTrue(trees.size() == 1, "The tree dropped " + trees.size() + " times");
        ItemStack dropped = trees.get(0).getItem().copy();
        helper.assertTrue(FirTreeItem.ornaments(dropped) == 2, "The dropped tree carries " + FirTreeItem.ornaments(dropped) + " ornaments");
        drops.forEach(ItemEntity::discard);
        FirTreeBlockEntity again = place(helper, dropped);
        helper.assertTrue(again.seed() == tree.seed(), "The tree grew again in another shape");
        helper.assertTrue(again.ornaments().get(firstHook()).is(Items.TORCH), "The torch did not come back");
        helper.assertTrue(again.ornaments().get("top").is(Items.NETHER_STAR), "The star did not come back");
        helper.succeed();
    }

    /**
     * Every tree grows its own way, the same seed always the same way, and every shape stays inside its three blocks: hooks in
     * the crown, limbs off the floor, the top under the block above.
     */
    public static void treesGrowTheirOwnWay(GameTestHelper helper) {
        org.joml.Vector3f at = new org.joml.Vector3f();
        for (FirSize size : FirSize.values()) {
            java.util.Set<Integer> counts = new java.util.HashSet<>();
            for (long seed = 0; seed < 200; seed++) {
                FirModel model = FirModel.of(seed, size);
                String tree = size + " tree of seed " + seed;
                counts.add(model.hooks().size());
                helper.assertTrue(model.hooks().size() <= size.maxHooks, tree + " grew more hooks than the station has nodes");
                helper.assertTrue(model.hook(firstHook()) != null && model.hook("top") != null, tree + " has no first hook or no top");
                com.pockyl.deck_the_fir.tree.FirPose pose = new com.pockyl.deck_the_fir.tree.FirPose(model);
                pose.compute();
                for (FirModel.Hook hook : model.hooks()) {
                    pose.hook(hook, at);
                    float out = (float) Math.sqrt(at.x * at.x + at.z * at.z);
                    helper.assertTrue(at.y > size.stand() - 1.0F && at.y < size.pixels() - 0.5F && out < size.reach(),
                            tree + ": hook " + hook.id() + " at " + at);
                }
            }
            helper.assertTrue(counts.size() > 5, size + " trees grow alike: only " + counts.size() + " hook counts in 200 seeds");
        }
        helper.succeed();
    }

    /** A tree from before there were sizes is three blocks tall, and grew the shape it has now from its seed. */
    public static void oldTreesStay(GameTestHelper helper) {
        CompoundTag saved = new CompoundTag();
        saved.putString("Name", "deck_the_fir:fir_tree");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "east");
        properties.putString("part", "middle");
        properties.putString("light", "12");
        saved.put("Properties", properties);
        BlockState state = net.minecraft.nbt.NbtUtils.readBlockState(helper.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK), saved);
        helper.assertTrue(FirTreeBlock.size(state) == FirSize.MEDIUM && state.getValue(FirTreeBlock.PART) == TreePart.MIDDLE
                && state.getValue(FirTreeBlock.LIGHT) == 12 && state.getValue(FirTreeBlock.FACING) == Direction.EAST, "An old tree reads as " + state);
        ItemStack item = new ItemStack(ModContent.FIR_TREE_ITEM);
        CompoundTag kept = new CompoundTag();
        kept.putString("id", "deck_the_fir:fir_tree");
        kept.putLong(FirTreeBlockEntity.SEED, 42L);
        item.set(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, net.minecraft.world.item.component.CustomData.of(kept));
        helper.assertTrue(FirTreeItem.size(item) == FirSize.MEDIUM, "An old item is " + FirTreeItem.size(item));
        // The names of the branches: what a saved ornament hangs on.
        int shapes = 0;
        for (long seed = 0; seed < 100; seed++) {
            for (FirModel.Hook hook : FirModel.of(seed, FirSize.MEDIUM).hooks()) {
                shapes = shapes * 31 + hook.id().hashCode();
            }
        }
        helper.assertTrue(shapes == MEDIUM_SHAPES, "Trees of three blocks grow another way: " + shapes);
        helper.succeed();
    }

    /** {@link #oldTreesStay}: the branches of a hundred trees of three blocks. It must never change: trees in worlds would. */
    private static final int MEDIUM_SHAPES = -1029554480;

    /** Tries to place {@code stack} on the floor; whether a tree stands there now. */
    private static boolean tryPlace(GameTestHelper helper, ItemStack stack) {
        try {
            place(helper, stack);
            return true;
        } catch (AssertionError | net.minecraft.gametest.framework.GameTestAssertException none) {
            // The game's own way to say that no block entity is there.
            return false;
        }
    }

    /** Whether a whole tree of {@code size} stands on the floor, and no more than that. */
    private static void assertStands(GameTestHelper helper, FirSize size) {
        for (int up = 0; up <= FirSize.MOST; up++) {
            BlockState state = helper.getBlockState(BASE.above(up));
            if (up >= size.blocks) {
                helper.assertFalse(state.is(ModContent.FIR_TREE), size + ": a block of the tree too many, " + up + " up");
                continue;
            }
            helper.assertTrue(state.is(ModContent.FIR_TREE) && state.getValue(FirTreeBlock.PART).height == up
                    && FirTreeBlock.size(state) == size, size + ": block " + up + " of the tree is " + state);
        }
    }

    private static List<ItemEntity> drops(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BASE)).inflate(4.0));
    }

    /** Every size stands whole, and whichever block is broken the whole tree goes and drops once, as tall as it was. */
    public static void everySizeStands(GameTestHelper helper) {
        for (FirSize size : FirSize.values()) {
            for (int broken = 0; broken < size.blocks; broken++) {
                FirTreeBlockEntity tree = place(helper, FirTreeItem.of(size));
                assertStands(helper, size);
                tree.hang("top", new ItemStack(Items.NETHER_STAR), null);
                helper.getLevel().destroyBlock(helper.absolutePos(BASE.above(broken)), true);
                for (int up = 0; up < size.blocks; up++) {
                    helper.assertTrue(helper.getBlockState(BASE.above(up)).isAir(), size + " broken at " + broken + ": block " + up + " still stands");
                }
                List<ItemEntity> drops = drops(helper);
                helper.assertTrue(drops.size() == 1 && FirTreeItem.size(drops.get(0).getItem()) == size
                        && FirTreeItem.ornaments(drops.get(0).getItem()) == 1, size + " broken at " + broken + " dropped " + drops);
                drops.forEach(ItemEntity::discard);
            }
        }
        helper.succeed();
    }

    /** A tree needs its room: one too tall for the place is refused, and one under a ceiling does not grow. */
    public static void needsItsRoom(GameTestHelper helper) {
        helper.setBlock(BASE.above(3), Blocks.STONE);
        helper.assertFalse(tryPlace(helper, FirTreeItem.of(FirSize.TALL)), "A tree of four blocks stands in a room of three");
        helper.assertTrue(tryPlace(helper, FirTreeItem.of(FirSize.MEDIUM)), "A tree of three blocks was refused");
        ItemStack meal = new ItemStack(Items.BONE_MEAL, 5);
        helper.assertFalse(net.minecraft.world.item.BoneMealItem.growCrop(meal, helper.getLevel(), helper.absolutePos(BASE)), "It grew into the ceiling");
        helper.assertTrue(meal.getCount() == 5, "Bone meal was wasted");
        assertStands(helper, FirSize.MEDIUM);
        helper.setBlock(BASE.above(3), Blocks.AIR);
        helper.assertTrue(net.minecraft.world.item.BoneMealItem.growCrop(meal, helper.getLevel(), helper.absolutePos(BASE)), "It did not grow");
        helper.assertTrue(meal.getCount() == 4, "Growing costs one bone meal, not " + (5 - meal.getCount()));
        assertStands(helper, FirSize.TALL);
        helper.succeed();
    }

    /** Bone meal grows a tree to the largest size, shears cut it to the smallest; nothing that hangs on it is ever lost. */
    public static void growsAndIsCut(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, FirTreeItem.of(FirSize.MEDIUM));
        long seed = tree.seed();
        int hung = 0;
        for (FirModel.Hook hook : tree.model().hooks()) {
            hung += tree.hang(hook.id(), new ItemStack(hook.isTop() ? Items.NETHER_STAR : Items.APPLE), null) ? 1 : 0;
        }
        tree.dress(decor -> decor.add(Decor.Piece.fresh(Decor.Kind.BEADS, 5, 0)), Decor.Kind.BEADS, true, null);
        ItemStack meal = new ItemStack(Items.BONE_MEAL, 5);
        for (FirSize size : new FirSize[] {FirSize.TALL, FirSize.GRAND}) {
            // On any of its blocks.
            net.minecraft.world.item.BoneMealItem.growCrop(meal, helper.getLevel(), helper.absolutePos(BASE.above(size.blocks - 2)));
            assertStands(helper, size);
            helper.assertTrue(tree.size() == size && tree.seed() == seed, "It grew into another tree");
            helper.assertTrue(tree.ornaments().count() == hung, size + " lost ornaments: " + tree.ornaments().count() + " of " + hung);
            helper.assertTrue(tree.ornaments().get("top").is(Items.NETHER_STAR), "The star left the top");
            tree.ornaments().all().keySet().forEach(hook -> helper.assertTrue(tree.model().hook(hook) != null, "An ornament hangs on no hook: " + hook));
        }
        helper.assertFalse(net.minecraft.world.item.BoneMealItem.growCrop(meal, helper.getLevel(), helper.absolutePos(BASE)), "It grew past the largest");
        helper.assertTrue(drops(helper).isEmpty(), "Something fell off a growing tree");
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        for (int blocks = FirSize.MOST - 1; blocks >= FirSize.LEAST - 1; blocks--) {
            FirSize size = FirSize.of(blocks);
            BlockPos base = helper.absolutePos(BASE);
            helper.getLevel().getBlockState(base).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(base), Direction.SOUTH, base, false));
            assertStands(helper, size);
            int fallen = drops(helper).stream().map(ItemEntity::getItem).filter(stack -> !stack.is(Items.SPRUCE_LEAVES)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(tree.ornaments().count() + fallen == hung, size + ": " + tree.ornaments().count() + " hang and " + fallen
                    + " fell of " + hung);
            helper.assertTrue(tree.ornaments().get("top").is(Items.NETHER_STAR) && tree.decor().get(5) != null, size + " lost its star or its beads");
            tree.ornaments().all().keySet().forEach(hook -> helper.assertTrue(tree.model().hook(hook) != null, "An ornament hangs on no hook: " + hook));
        }
        drops(helper).forEach(ItemEntity::discard);
        helper.succeed();
    }

    /**
     * The tree is dressed by settings, not items, added one by one: whatever a client sends is brought into range, an unknown
     * kind changes nothing, two strings of lights keep apart, one snow to a tree, string lights light the place, a decoration
     * comes off again, a ready dress puts on a whole list, and a tree taken down keeps its dress.
     */
    public static void dressedBySettings(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        CompoundTag wild = new CompoundTag();
        wild.putInt("Id", 7);
        wild.putString("Kind", "lights");
        wild.putByte("Style", (byte) 99);
        wild.putByte("Mode", (byte) -4);
        wild.putByte("Amount", (byte) 9);
        wild.putIntArray("Colors", new int[] {-1, 40, 3, 3, 5, 6, 7, 8});
        wild.putByte("From", (byte) 120);
        wild.putByte("To", (byte) 30);
        decor(tree, player, FirStation.ADD, wild);
        Decor.Piece lights = tree.decor().get(7);
        helper.assertTrue(lights != null, "The lights were not added");
        helper.assertTrue(lights.style() == Decor.Kind.LIGHTS.styles - 1 && lights.mode() == 0 && lights.amount() == 3,
                "Out of range settings were kept: " + lights);
        helper.assertTrue(java.util.Arrays.equals(lights.colors(), new int[] {3, 5, 6, 7}), "Colours: " + java.util.Arrays.toString(lights.colors()));
        helper.assertTrue(lights.from() == 30 && lights.to() == Decor.WHOLE, "Band " + lights.from() + ".." + lights.to());
        helper.assertTrue(helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) >= 10, "String lights give no light");
        CompoundTag unknown = new CompoundTag();
        unknown.putInt("Id", 8);
        unknown.putString("Kind", "fireworks");
        decor(tree, player, FirStation.ADD, unknown);
        decor(tree, player, FirStation.ADD, Decor.Piece.fresh(Decor.Kind.LIGHTS, 7, 0).save());
        helper.assertTrue(tree.decor().pieces().size() == 1, "An unknown kind or a taken id was added: " + tree.decor().pieces());
        Decor.Piece second = Decor.Piece.fresh(Decor.Kind.LIGHTS, 9, tree.decor().freeTurn(Decor.Kind.LIGHTS));
        decor(tree, player, FirStation.ADD, second.save());
        int apart = Math.floorMod(second.turn() - lights.turn(), 360);
        helper.assertTrue(tree.decor().pieces().size() == 2 && Math.min(apart, 360 - apart) >= 90,
                "A second string of lights lies on the first: turns " + lights.turn() + " and " + second.turn());
        decor(tree, player, FirStation.ADD, Decor.Piece.fresh(Decor.Kind.SNOW, 10, 0).save());
        decor(tree, player, FirStation.ADD, Decor.Piece.fresh(Decor.Kind.SNOW, 11, 0).save());
        helper.assertTrue(tree.decor().pieces().size() == 3, "Snow twice: " + tree.decor().pieces());
        decor(tree, player, FirStation.SET, second.look(Decor.SWAGS, Decor.CONE, Decor.CHASE, 1, new int[] {Decor.RED}).save());
        helper.assertTrue(tree.decor().get(9).style() == Decor.SWAGS && tree.decor().get(9).turn() == second.turn(), "Not changed");
        CompoundTag remove = new CompoundTag();
        remove.putString(FirStation.OP, FirStation.REMOVE);
        remove.putInt(FirStation.PIECE_ID, 10);
        FirLogic.act(tree, player, FirStation.DECOR, remove);
        helper.assertTrue(tree.decor().get(10) == null && tree.decor().pieces().size() == 2, "The snow did not come off");
        helper.assertTrue(tree.lastChange().kind() == FirTreeBlockEntity.Change.Kind.DECOR, "The clients are not told of the dress");
        helper.getLevel().destroyBlock(helper.absolutePos(BASE), true);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BASE)).inflate(3.0));
        ItemStack dropped = drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(ModContent.FIR_TREE_ITEM)).findFirst()
                .orElseThrow(() -> new AssertionError("The tree dropped nothing")).copy();
        drops.forEach(ItemEntity::discard);
        FirTreeBlockEntity again = place(helper, dropped);
        helper.assertTrue(again.decor().pieces().size() == 2 && lights.equals(again.decor().get(7)), "The dress did not come back: "
                + again.decor().pieces());
        CompoundTag all = new CompoundTag();
        all.putString(FirStation.OP, FirStation.ALL);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        list.add(Decor.Piece.fresh(Decor.Kind.GARLAND, 20, 120).save());
        list.add(Decor.Piece.fresh(Decor.Kind.RAIN, 21, 60).save());
        all.put(FirStation.PIECES, list);
        FirLogic.act(again, player, FirStation.DECOR, all);
        helper.assertTrue(again.decor().pieces().size() == 2 && again.decor().get(20) != null && again.decor().get(7) == null,
                "A ready dress was not put on instead: " + again.decor().pieces());
        helper.assertTrue(helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) == 0, "No lights, yet the tree glows");
        helper.succeed();
    }

    /** A tree saved before decorations were added one by one keeps what it wore: each kind that was on, over the whole tree. */
    public static void oldDressRead(GameTestHelper helper) {
        CompoundTag old = new CompoundTag();
        CompoundTag lights = new CompoundTag();
        lights.putBoolean("On", true);
        lights.putByte("Style", (byte) Decor.SWAGS);
        lights.putByte("Mode", (byte) Decor.CHASE);
        lights.putIntArray("Colors", new int[] {Decor.RED, Decor.GREEN});
        old.put("lights", lights);
        CompoundTag garland = new CompoundTag();
        garland.putBoolean("On", false);
        old.put("garland", garland);
        CompoundTag snow = new CompoundTag();
        snow.putBoolean("On", true);
        snow.putByte("Amount", (byte) 3);
        old.put("snow", snow);
        Decor decor = new Decor();
        decor.load(old);
        List<Decor.Piece> pieces = decor.pieces();
        helper.assertTrue(pieces.size() == 2 && pieces.get(0).kind() == Decor.Kind.LIGHTS && pieces.get(1).kind() == Decor.Kind.SNOW,
                "Old dress read as " + pieces);
        Decor.Piece first = pieces.get(0);
        helper.assertTrue(first.style() == Decor.SWAGS && first.mode() == Decor.CHASE && first.whole() && pieces.get(1).amount() == 3,
                "Old settings lost: " + pieces);
        Decor again = new Decor();
        again.load(decor.save());
        helper.assertTrue(again.pieces().equals(pieces), "Saved and read again: " + again.pieces());
        helper.succeed();
    }

    private static void decor(FirTreeBlockEntity tree, Player player, String op, CompoundTag piece) {
        CompoundTag data = new CompoundTag();
        data.putString(FirStation.OP, op);
        data.put(FirStation.PIECE, piece);
        FirLogic.act(tree, player, FirStation.DECOR, data);
    }

    /**
     * A new tree comes bare and dark, so the player starts the dress; string lights put on light it, lights
     * hung on it light the place up, and it goes dark again when they are taken.
     */
    public static void lightFollowsLights(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        helper.assertTrue(tree.decor().isBare() && helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) == 0,
                "A new tree is dressed or glows: " + tree.decor().pieces() + ", light " + helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT));
        tree.dress(decor -> decor.add(Decor.Piece.fresh(Decor.Kind.LIGHTS, 1, 0)), Decor.Kind.LIGHTS, true, null);
        helper.assertTrue(helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) == 10,
                "Warm lights give " + helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT));
        tree.dress(decor -> decor.remove(1), Decor.Kind.LIGHTS, false, null);
        helper.assertTrue(helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) == 0, "A bare tree glows");
        List<String> hooks = tree.model().hooks().stream().map(FirModel.Hook::id).toList();
        for (int i = 0; i < 6; i++) {
            tree.hang(hooks.get(i), new ItemStack(Items.GLOWSTONE), null);
        }
        int lit = helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT);
        helper.assertTrue(lit >= 12, "Six glowstones light the tree to " + lit);
        helper.assertTrue(helper.getBlockState(BASE.above(2)).getValue(FirTreeBlock.LIGHT) == lit, "The top block is not lit");
        // The light engine catches up within a few ticks.
        helper.succeedWhen(() -> {
            int light = helper.getLevel().getBrightness(LightLayer.BLOCK, helper.absolutePos(BASE.above()));
            helper.assertTrue(light >= 12, "The light around the tree is " + light);
            for (int i = 0; i < 6; i++) {
                tree.take(hooks.get(i), null);
            }
            helper.assertTrue(helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) == 0, "The tree glows with nothing on it");
        });
    }

    private static CompoundTag hookData(String hook) {
        CompoundTag data = new CompoundTag();
        data.putString(FirStation.HOOK, hook);
        return data;
    }

    /**
     * A click on a free hook hangs one of the cursor's stack, never what the hand holds; a take, however it was clicked, puts the
     * ornament back into the inventory at once.
     */
    public static void hangFromCursorAndTakeBack(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKIE, 5));
        String hook = firstHook();
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertFalse(tree.ornaments().has(hook), "The hand's cookie was hung with an empty cursor");
        helper.assertTrue(player.getMainHandItem().getCount() == 5, "The hand gave " + (5 - player.getMainHandItem().getCount()));
        player.containerMenu.setCarried(new ItemStack(Items.APPLE, 3));
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.APPLE), "Nothing hangs on the hook");
        helper.assertTrue(player.containerMenu.getCarried().getCount() == 2, "The cursor holds " + player.containerMenu.getCarried().getCount());
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertTrue(player.containerMenu.getCarried().getCount() == 2, "A taken hook used up an apple");
        FirLogic.act(tree, player, FirStation.TAKE, hookData(hook));
        helper.assertFalse(tree.ornaments().has(hook), "The apple still hangs");
        helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 1, "The inventory holds " + player.getInventory().countItem(Items.APPLE));
        helper.assertTrue(player.containerMenu.getCarried().getCount() == 2, "The take touched the cursor's stack");
        helper.succeed();
    }

    /** A swap hangs one of the cursor's stack and gives the old one back; with an empty cursor it changes nothing. */
    public static void cursorOnlyAndSwap(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
        player.containerMenu.setCarried(new ItemStack(Items.GOLD_NUGGET, 2));
        String hook = firstHook();
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.GOLD_NUGGET), "The cursor's nugget was not hung");
        player.containerMenu.setCarried(ItemStack.EMPTY);
        FirLogic.act(tree, player, FirStation.SWAP, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.GOLD_NUGGET), "A swap with an empty cursor hung the hand's apple");
        player.containerMenu.setCarried(new ItemStack(Items.COOKIE, 2));
        FirLogic.act(tree, player, FirStation.SWAP, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.COOKIE), "The swap did not hang the cookie");
        helper.assertTrue(player.containerMenu.getCarried().getCount() == 1, "The swap used " + (2 - player.containerMenu.getCarried().getCount()) + " cookies");
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_NUGGET) == 1, "The nugget did not come back");
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "The swap used the hand's apples");
        helper.succeed();
    }

    /** An ornament moved to a free hook leaves its old one; a taken hook refuses it. */
    public static void moveToFreeHook(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        List<String> hooks = tree.model().hooks().stream().map(FirModel.Hook::id).toList();
        tree.hang(hooks.get(0), new ItemStack(Items.APPLE), null);
        tree.hang(hooks.get(2), new ItemStack(Items.COOKIE), null);
        CompoundTag data = hookData(hooks.get(2));
        data.putString(FirStation.FROM, hooks.get(0));
        FirLogic.act(tree, player, FirStation.MOVE, data);
        helper.assertTrue(tree.ornaments().get(hooks.get(0)).is(Items.APPLE), "The apple went onto a taken hook");
        data.putString(FirStation.HOOK, hooks.get(1));
        FirLogic.act(tree, player, FirStation.MOVE, data);
        helper.assertTrue(tree.ornaments().get(hooks.get(1)).is(Items.APPLE), "The apple did not move");
        helper.assertFalse(tree.ornaments().has(hooks.get(0)), "The old hook still holds it");
        helper.succeed();
    }

    /** What a client is sent shows the same ornaments and tells what changed last, by whom. */
    public static void clientsSeeTheSameList(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        List<String> hooks = tree.model().hooks().stream().map(FirModel.Hook::id).toList();
        tree.hang(hooks.get(3), new ItemStack(Items.LANTERN), player);
        tree.hang("top", new ItemStack(Items.NETHER_STAR), player);
        CompoundTag sent = tree.getUpdateTag(helper.getLevel().registryAccess());
        FirTreeBlockEntity seen = new FirTreeBlockEntity(tree.getBlockPos(), tree.getBlockState());
        seen.loadWithComponents(sent, helper.getLevel().registryAccess());
        helper.assertTrue(seen.ornaments().all().keySet().equals(tree.ornaments().all().keySet()), "The client sees other hooks taken");
        helper.assertTrue(seen.ornaments().get("top").is(Items.NETHER_STAR), "The client sees no star");
        FirTreeBlockEntity.Change last = seen.lastChange();
        helper.assertTrue(last.kind() == FirTreeBlockEntity.Change.Kind.HANG && last.hook().equals("top") && last.player() == player.getId(),
                "The client is told " + last);
        helper.succeed();
    }
}
