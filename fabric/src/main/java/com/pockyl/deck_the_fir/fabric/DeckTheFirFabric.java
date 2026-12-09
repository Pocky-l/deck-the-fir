package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.registry.PockyModsTab;

/** Fabric entry point. */
public final class DeckTheFirFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        DeckTheFir.init(FabricLoader.getInstance().getConfigDir());
        PockyModsTab.register(() -> new ItemStack(Items.SPRUCE_SAPLING), DeckTheFir::fillTab);
    }
}
