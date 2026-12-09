package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ClientModInitializer;

import com.pockyl.deck_the_fir.client.DeckTheFirClient;

/** Fabric client entry point. */
public final class DeckTheFirFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        DeckTheFirClient.init();
    }
}
