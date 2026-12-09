package com.pockyl.deck_the_fir.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The colour a hanging light glows in. Read from the item's name once per item: soul fire blue, redstone red, sea lanterns
 * and end rods cold white, froglights their own colours, every other light a warm candle yellow.
 */
final class OrnamentGlow {
    private static final int WARM = 0xFFC468;
    private static final Map<Item, Integer> COLOURS = new IdentityHashMap<>();
    private static final String[][] BY_NAME = {
            {"soul", "5FD3F0"},
            {"redstone", "FF4A32"},
            {"sea_lantern", "CFF3FF"},
            {"end_rod", "F2EEFF"},
            {"beacon", "CFF3FF"},
            {"sea_pickle", "B8F0C8"},
            {"conduit", "B8E8FF"},
            {"verdant", "A6F07A"},
            {"pearlescent", "F7B8EC"},
            {"ochre", "FFD866"},
            {"amethyst", "C9A0FF"},
            {"nether_star", "FFF6D8"},
            {"crying_obsidian", "B060FF"},
            {"magma", "FF7A2A"},
    };

    private OrnamentGlow() {
    }

    static int colour(ItemStack stack) {
        return COLOURS.computeIfAbsent(stack.getItem(), OrnamentGlow::find);
    }

    private static int find(Item item) {
        String name = BuiltInRegistries.ITEM.getKey(item).getPath();
        for (String[] entry : BY_NAME) {
            if (name.contains(entry[0])) {
                return Integer.parseInt(entry[1], 16);
            }
        }
        return WARM;
    }
}
