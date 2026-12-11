package com.pockyl.deck_the_fir.forge;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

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
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> ItemProperties.register(ModContent.FIR_TREE_ITEM,
                DeckTheFirClient.SIZE_PROPERTY, (stack, level, holder, seed) -> DeckTheFirClient.sizeProperty(stack))));
        DeckTheFirClient.init();
    }
}
