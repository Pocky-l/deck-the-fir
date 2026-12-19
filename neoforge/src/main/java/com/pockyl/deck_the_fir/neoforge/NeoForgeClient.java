package com.pockyl.deck_the_fir.neoforge;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;

/** NeoForge client entry point, loaded on a client only. */
final class NeoForgeClient {
    private NeoForgeClient() {
    }

    static void init(IEventBus modBus) {
        // Minecraft 26.4: block entity renderers and item model properties are client registries; a renderer is named as its
        // block entity type.
        DeferredRegister<BlockEntityRendererProvider<?, ?>> renderers =
                DeferredRegister.create(ClientRegistries.BLOCK_ENTITY_RENDERER, DeckTheFir.MOD_ID);
        BlockEntityRendererProvider<FirTreeBlockEntity, FirRenderer.State> tree = FirRenderer::new;
        renderers.register("fir_tree", () -> tree);
        renderers.register(modBus);
        DeferredRegister<MapCodec<? extends RangeSelectItemModelProperty>> properties =
                DeferredRegister.create(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, DeckTheFir.MOD_ID);
        properties.register(DeckTheFirClient.SIZE_PROPERTY.getPath(), DeckTheFirClient::sizeProperty);
        properties.register(modBus);
        DeckTheFirClient.init();
    }
}
