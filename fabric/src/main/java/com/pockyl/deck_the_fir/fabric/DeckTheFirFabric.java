package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.registry.PockyModsTab;

import java.util.function.BiFunction;

/** Fabric entry point. */
public final class DeckTheFirFabric implements ModInitializer {
    private static <T extends BlockEntity> BlockEntityType<T> entityType(BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return FabricBlockEntityTypeBuilder.create(factory::apply, blocks).build();
    }

    @Override
    public void onInitialize() {
        ModContent.blocks((name, value) -> Registry.register(BuiltInRegistries.BLOCK, DeckTheFir.id(name), value));
        ModContent.items((name, value) -> Registry.register(BuiltInRegistries.ITEM, DeckTheFir.id(name), value));
        ModContent.blockEntities((name, value) -> Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, DeckTheFir.id(name), value),
                DeckTheFirFabric::entityType);
        ModContent.sounds((name, value) -> Registry.register(BuiltInRegistries.SOUND_EVENT, DeckTheFir.id(name), value));
        DeckTheFir.init(FabricLoader.getInstance().getConfigDir());
        PockyModsTab.register(() -> new ItemStack(Items.SPRUCE_SAPLING), output -> DeckTheFir.fillTab(output::accept));
    }
}
