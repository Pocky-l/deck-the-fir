package com.pockyl.deck_the_fir.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeItem;
import com.pockyl.deck_the_fir.tree.TreeEvents;
import com.pockyl.diegesis.api.client.DiegesisClient;

/** Client setup, the same on both loaders; only loaded on a client. */
public final class DeckTheFirClient {
    /** The item model property that picks a tree's picture by its size: a tenth for each block. */
    public static final ResourceLocation SIZE_PROPERTY = DeckTheFir.id("size");

    private DeckTheFirClient() {
    }

    public static float sizeProperty(ItemStack stack) {
        return FirTreeItem.size(stack).blocks / 10.0F;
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
