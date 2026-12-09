package com.pockyl.deck_the_fir.forge;

import net.minecraftforge.eventbus.api.IEventBus;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;

/** Forge client entry point, loaded on a client only. */
final class ForgeClient {
    private ForgeClient() {
    }

    static void init(IEventBus modBus) {
        DeckTheFirClient.init();
    }
}
