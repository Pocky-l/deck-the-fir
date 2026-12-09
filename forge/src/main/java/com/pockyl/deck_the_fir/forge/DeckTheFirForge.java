package com.pockyl.deck_the_fir.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.RegisterEvent;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.registry.PockyModsTab;

import java.util.function.BiFunction;

/** Forge entry point. */
@Mod(DeckTheFir.MOD_ID)
public final class DeckTheFirForge {
    // The context passed to the constructor is newer than the oldest Forge 47 the mod accepts.
    @SuppressWarnings("removal")
    public DeckTheFirForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(DeckTheFirForge::register);
        DeckTheFir.init(FMLPaths.CONFIGDIR.get());
        PockyModsTab.register(modBus, () -> new ItemStack(Items.SPRUCE_SAPLING), DeckTheFir::fillTab);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeClient.init(modBus);
        }
    }

    private static <T extends BlockEntity> BlockEntityType<T> entityType(BiFunction<BlockPos, BlockState, T> factory, Block... blocks) {
        return BlockEntityType.Builder.of(factory::apply, blocks).build(null);
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> ModContent.blocks((name, value) -> helper.register(DeckTheFir.id(name), value)));
        event.register(Registries.ITEM, helper -> ModContent.items((name, value) -> helper.register(DeckTheFir.id(name), value)));
        event.register(Registries.BLOCK_ENTITY_TYPE,
                helper -> ModContent.blockEntities((name, value) -> helper.register(DeckTheFir.id(name), value),
                        DeckTheFirForge::entityType));
        event.register(Registries.SOUND_EVENT, helper -> ModContent.sounds((name, value) -> helper.register(DeckTheFir.id(name), value)));
    }
}
