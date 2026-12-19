package com.pockyl.deck_the_fir.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.TreeEvents;
import com.pockyl.diegesis.api.client.DiegesisClient;

/** Client setup, the same on both loaders; only loaded on a client. */
public final class DeckTheFirClient {
    /** The fir's size as a number for item models; each loader registers it (Minecraft 26.4: a client registry). */
    public static final Identifier SIZE_PROPERTY = DeckTheFir.id("size");

    private DeckTheFirClient() {
    }

    /** The type of {@link #SIZE_PROPERTY}. */
    public static MapCodec<? extends RangeSelectItemModelProperty> sizeProperty() {
        return FirSizeProperty.CODEC;
    }

    public static void init() {
        TreeEvents.set(new ClientTreeEvents());
        for (FirSize size : FirSize.values()) {
            FirScene.register(size);
            DiegesisClient.registerBehavior(FirStation.id(size), Decorating::new);
            DiegesisClient.registerPuppet(FirStation.id(size), FirFigures::create);
        }
    }
}
