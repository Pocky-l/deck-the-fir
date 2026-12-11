package com.pockyl.deck_the_fir.neoforge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.registries.RegisterEvent;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.gametest.ModGameTests;
import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.registry.PockyModsTab;

import java.util.Set;
import java.util.function.BiFunction;

/** NeoForge entry point. */
@Mod(DeckTheFir.MOD_ID)
public final class DeckTheFirNeoForge {
    public DeckTheFirNeoForge(IEventBus modBus, Dist dist) {
        modBus.addListener(DeckTheFirNeoForge::register);
        DeckTheFir.init(FMLPaths.CONFIGDIR.get());
        PockyModsTab.register(modBus, () -> new ItemStack(Items.SPRUCE_SAPLING), output -> DeckTheFir.fillTab(output::accept));
        ModGameTests.register(modBus);
        if (dist == Dist.CLIENT) {
            NeoForgeClient.init(modBus);
        }
    }

    private static <T extends BlockEntity> BlockEntityType<T> entityType(BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return new BlockEntityType<>(factory::apply, Set.of(blocks));
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> ModContent.blocks((name, value) -> helper.register(DeckTheFir.id(name), value)));
        event.register(Registries.ITEM, helper -> ModContent.items((name, value) -> helper.register(DeckTheFir.id(name), value)));
        event.register(Registries.BLOCK_ENTITY_TYPE,
                helper -> ModContent.blockEntities((name, value) -> helper.register(DeckTheFir.id(name), value),
                        DeckTheFirNeoForge::entityType));
        event.register(Registries.SOUND_EVENT, helper -> ModContent.sounds((name, value) -> helper.register(DeckTheFir.id(name), value)));
    }
}
