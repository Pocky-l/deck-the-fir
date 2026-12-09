package com.pockyl.deck_the_fir.forge;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.registry.PockyModsTab;

/** Forge entry point. */
@Mod(DeckTheFir.MOD_ID)
public final class DeckTheFirForge {
    // The context passed to the constructor is newer than the oldest Forge 47 the mod accepts.
    @SuppressWarnings("removal")
    public DeckTheFirForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        DeckTheFir.init(FMLPaths.CONFIGDIR.get());
        PockyModsTab.register(modBus, () -> new ItemStack(Items.SPRUCE_SAPLING), DeckTheFir::fillTab);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ForgeClient.init(modBus);
        }
    }
}
