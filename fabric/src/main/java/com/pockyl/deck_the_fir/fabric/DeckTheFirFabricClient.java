package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;

/** Fabric client entry point. */
public final class DeckTheFirFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Minecraft 26.4: block entity renderers and item model properties are client registries; a renderer is named as its
        // block entity type.
        BlockEntityRendererProvider<FirTreeBlockEntity, FirRenderer.State> tree = FirRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(ModContent.FIR_TREE_ENTITY),
                tree);
        Registry.register(BuiltInClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, DeckTheFirClient.SIZE_PROPERTY,
                DeckTheFirClient.sizeProperty());
        DeckTheFirClient.init();
    }
}
