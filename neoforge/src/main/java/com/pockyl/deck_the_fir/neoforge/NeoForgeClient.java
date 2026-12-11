package com.pockyl.deck_the_fir.neoforge;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.IEventBus;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.registry.ModContent;

/** NeoForge client entry point, loaded on a client only. */
final class NeoForgeClient {
    private NeoForgeClient() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.FIR_TREE_ENTITY, FirRenderer::new));
        DeckTheFirClient.init();
    }
}
