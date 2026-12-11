package com.pockyl.deck_the_fir.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import com.pockyl.deck_the_fir.tree.FirTreeItem;

/** The item model property that picks a tree's picture by its size, in blocks. */
record FirSizeProperty() implements RangeSelectItemModelProperty {
    static final MapCodec<FirSizeProperty> CODEC = MapCodec.unit(new FirSizeProperty());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        return FirTreeItem.size(stack).blocks;
    }

    @Override
    public MapCodec<FirSizeProperty> type() {
        return CODEC;
    }
}
