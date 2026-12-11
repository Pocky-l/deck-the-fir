package com.pockyl.deck_the_fir.client;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.mixin.ItemModelPropertiesAccessor;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.TreeEvents;
import com.pockyl.diegesis.api.client.DiegesisClient;

/** Client setup, the same on both loaders; only loaded on a client. */
public final class DeckTheFirClient {
    private DeckTheFirClient() {
    }

    public static void init() {
        TreeEvents.set(new ClientTreeEvents());
        ItemModelPropertiesAccessor.deck_the_fir$properties().put(DeckTheFir.id("size"), FirSizeProperty.CODEC);
        for (FirSize size : FirSize.values()) {
            FirScene.register(size);
            DiegesisClient.registerBehavior(FirStation.id(size), Decorating::new);
            DiegesisClient.registerPuppet(FirStation.id(size), FirFigures::create);
        }
    }
}
