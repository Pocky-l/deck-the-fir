package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.registry.ModContent;

/** Fabric client entry point. */
public final class DeckTheFirFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(ModContent.FIR_TREE_ENTITY, FirRenderer::new);
        // The stand's bow has see-through pixels (Forge reads render_type from the model).
        BlockRenderLayerMap.INSTANCE.putBlock(ModContent.FIR_TREE, RenderType.cutout());
        ItemProperties.register(ModContent.FIR_TREE_ITEM, DeckTheFirClient.SIZE_PROPERTY,
                (stack, level, holder, seed) -> DeckTheFirClient.sizeProperty(stack));
        DeckTheFirClient.init();
    }
}
