package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.registry.ModContent;

/** Fabric client entry point. */
public final class DeckTheFirFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModContent.FIR_TREE_ENTITY, FirRenderer::new);
        // The stand's bow has see-through pixels (NeoForge reads render_type from the model).
        BlockRenderLayerMap.putBlock(ModContent.FIR_TREE, ChunkSectionLayer.CUTOUT);
        DeckTheFirClient.init();
    }
}
