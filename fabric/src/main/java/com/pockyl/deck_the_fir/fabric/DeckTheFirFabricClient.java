package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.registry.ModContent;

/** Fabric client entry point. */
public final class DeckTheFirFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModContent.FIR_TREE_ENTITY, FirRenderer::new);
        DeckTheFirClient.init();
    }
}
