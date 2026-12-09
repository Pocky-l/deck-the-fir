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
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.station.FirLogic;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirModel;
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

    public static void modLoads(GameTestHelper helper) {
        helper.succeed();
    }

    /** Places a tree from {@code stack} on a stone floor, the placer looking north. */
    private static FirTreeBlockEntity place(GameTestHelper helper, ItemStack stack) {
        helper.setBlock(FLOOR, Blocks.STONE);
        Player player = helper.makeMockPlayer();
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

    private static String firstHook() {
        return FirModel.get().hooks().get(0).id();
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
        helper.assertTrue(FirModel.get().hooks().size() > 40, "The model has only " + FirModel.get().hooks().size() + " hooks");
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
        helper.assertTrue(again.ornaments().get(firstHook()).is(Items.TORCH), "The torch did not come back");
        helper.assertTrue(again.ornaments().get("top").is(Items.NETHER_STAR), "The star did not come back");
        helper.succeed();
    }

    /** A bare tree gives no light; lights hung on it light the place up, and it goes dark when they are taken. */
    public static void lightFollowsLights(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        helper.assertTrue(helper.getBlockState(BASE).getValue(FirTreeBlock.LIGHT) == 0, "A bare tree glows");
        List<String> hooks = FirModel.get().hooks().stream().map(FirModel.Hook::id).toList();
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

    /** A click on a free hook hangs one of what the hand holds; a click on the ornament puts it back into the inventory. */
    public static void hangFromHandAndTakeBack(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 3));
        String hook = firstHook();
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.APPLE), "Nothing hangs on the hook");
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "The hand holds " + player.getMainHandItem().getCount());
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "A taken hook used up an apple");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        FirLogic.act(tree, player, FirStation.TAKE, hookData(hook));
        helper.assertFalse(tree.ornaments().has(hook), "The apple still hangs");
        helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 1, "The inventory holds " + player.getInventory().countItem(Items.APPLE));
        helper.succeed();
    }

    /** The cursor's stack goes before the hand's; a swap hangs the new thing and gives the old one back. */
    public static void cursorFirstAndSwap(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
        player.containerMenu.setCarried(new ItemStack(Items.GOLD_NUGGET, 2));
        String hook = firstHook();
        FirLogic.act(tree, player, FirStation.HANG, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.GOLD_NUGGET), "The hand's apple was hung before the cursor's nugget");
        player.containerMenu.setCarried(ItemStack.EMPTY);
        FirLogic.act(tree, player, FirStation.SWAP, hookData(hook));
        helper.assertTrue(tree.ornaments().get(hook).is(Items.APPLE), "The swap did not hang the apple");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "The swap used " + (2 - player.getMainHandItem().getCount()) + " apples");
        helper.assertTrue(player.getInventory().countItem(Items.GOLD_NUGGET) == 1, "The nugget did not come back");
        helper.succeed();
    }

    /** An ornament moved to a free hook leaves its old one; a taken hook refuses it. */
    public static void moveToFreeHook(GameTestHelper helper) {
        FirTreeBlockEntity tree = place(helper, new ItemStack(ModContent.FIR_TREE_ITEM));
        Player player = helper.makeMockPlayer();
        List<String> hooks = FirModel.get().hooks().stream().map(FirModel.Hook::id).toList();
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
        Player player = helper.makeMockPlayer();
        List<String> hooks = FirModel.get().hooks().stream().map(FirModel.Hook::id).toList();
        tree.hang(hooks.get(3), new ItemStack(Items.LANTERN), player);
        tree.hang("top", new ItemStack(Items.NETHER_STAR), player);
        CompoundTag sent = tree.getUpdateTag();
        FirTreeBlockEntity seen = new FirTreeBlockEntity(tree.getBlockPos(), tree.getBlockState());
        seen.load(sent);
        helper.assertTrue(seen.ornaments().all().keySet().equals(tree.ornaments().all().keySet()), "The client sees other hooks taken");
        helper.assertTrue(seen.ornaments().get("top").is(Items.NETHER_STAR), "The client sees no star");
        FirTreeBlockEntity.Change last = seen.lastChange();
        helper.assertTrue(last.kind() == FirTreeBlockEntity.Change.Kind.HANG && last.hook().equals("top") && last.player() == player.getId(),
                "The client is told " + last);
        helper.succeed();
    }
}
