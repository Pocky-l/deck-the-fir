package com.pockyl.deck_the_fir.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.tree.FirTreeBlock;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.deck_the_fir.tree.FirTreeItem;

import java.util.function.BiFunction;

/**
 * The mod's block, item and block entity. Made and named here, registered by each loader through a {@link Sink} in the order
 * blocks, items, block entities; the fields are filled as they are registered.
 */
public final class ModContent {
    public static Block FIR_TREE;
    public static Item FIR_TREE_ITEM;
    /** A glass bauble in each dye colour, in the dyes' order. */
    public static final java.util.List<Item> BAUBLES = new java.util.ArrayList<>();
    public static Item STAR_TOPPER;
    public static BlockEntityType<FirTreeBlockEntity> FIR_TREE_ENTITY;

    private ModContent() {
    }

    @FunctionalInterface
    public interface Sink<T> {
        void register(String name, T value);
    }

    public static void blocks(Sink<Block> sink) {
        // Needles brush when the tree is set up or taken down; stepped on, it is the wooden stand.
        SoundType sound = new SoundType(1.0F, 1.0F, ModSounds.TREE_BREAK, SoundEvents.AZALEA_LEAVES_STEP, ModSounds.TREE_PLACE,
                ModSounds.TREE_HIT, SoundEvents.AZALEA_LEAVES_FALL);
        FIR_TREE = new FirTreeBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, DeckTheFir.id("fir_tree"))).mapColor(MapColor.PLANT)
                .strength(0.8F).sound(sound)
                .noOcclusion().dynamicShape().pushReaction(PushReaction.POPPED)
                .isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, nearPlane) -> false).lightLevel(state -> state.getValue(FirTreeBlock.LIGHT)));
        sink.register("fir_tree", FIR_TREE);
    }

    public static void items(Sink<Item> sink) {
        FIR_TREE_ITEM = new FirTreeItem(FIR_TREE, properties("fir_tree").useBlockDescriptionPrefix().stacksTo(16));
        sink.register("fir_tree", FIR_TREE_ITEM);
        BAUBLES.clear();
        for (net.minecraft.world.item.DyeColor dye : net.minecraft.world.item.DyeColor.values()) {
            String name = dye.getName() + "_bauble";
            Item bauble = new Item(properties(name));
            BAUBLES.add(bauble);
            sink.register(name, bauble);
        }
        STAR_TOPPER = new Item(properties("star_topper").stacksTo(16));
        sink.register("star_topper", STAR_TOPPER);
    }

    /** An item's properties: they carry its name from the start. */
    private static Item.Properties properties(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, DeckTheFir.id(name)));
    }

    /** Makes block entity types: vanilla's builder takes a supplier type only the loaders can name. */
    @FunctionalInterface
    public interface EntityTypes {
        <T extends BlockEntity> BlockEntityType<T> create(BiFunction<BlockPos, BlockState, T> factory, Block... blocks);
    }

    public static void blockEntities(Sink<BlockEntityType<?>> sink, EntityTypes types) {
        FIR_TREE_ENTITY = types.create(FirTreeBlockEntity::new, FIR_TREE);
        sink.register("fir_tree", FIR_TREE_ENTITY);
    }

    public static void sounds(Sink<SoundEvent> sink) {
        ModSounds.register(sink);
    }
}
