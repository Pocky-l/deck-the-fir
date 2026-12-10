package com.pockyl.deck_the_fir.client;

import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.TreeEvents;
import com.pockyl.diegesis.api.client.DiegesisClient;

/** Client setup, the same on both loaders; only loaded on a client. */
public final class DeckTheFirClient {
    private DeckTheFirClient() {
    }

    public static void init() {
        TreeEvents.set(new ClientTreeEvents());
        FirScene.register();
        DiegesisClient.registerBehavior(FirStation.ID, Decorating::new);
        DiegesisClient.registerPuppet(FirStation.ID, FirFigures::create);
    }
}
