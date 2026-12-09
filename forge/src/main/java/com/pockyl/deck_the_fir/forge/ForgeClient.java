package com.pockyl.deck_the_fir.forge;

import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;
import com.pockyl.deck_the_fir.client.FirRenderer;
import com.pockyl.deck_the_fir.registry.ModContent;

/** Forge client entry point, loaded on a client only. */
final class ForgeClient {
    private ForgeClient() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ModContent.FIR_TREE_ENTITY, FirRenderer::new));
        DeckTheFirClient.init();
    }
}
