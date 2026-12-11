package com.pockyl.deck_the_fir;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;
import org.slf4j.Logger;

import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.station.FirStation;

import java.nio.file.Path;
import java.util.function.Consumer;

/** Constants and setup of the mod, the same on the client and the server. */
public final class DeckTheFir {
    public static final String MOD_ID = "deck_the_fir";
    public static final Logger LOGGER = LogUtils.getLogger();

    private DeckTheFir() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Called during mod setup on both sides, with the loader's config folder. */
    public static void init(Path configDirectory) {
        FirStation.register();
    }

    /** The mod's items in the shared creative tab. */
    public static void fillTab(Consumer<ItemLike> output) {
        output.accept(ModContent.FIR_TREE_ITEM);
        output.accept(ModContent.STAR_TOPPER);
        ModContent.BAUBLES.forEach(output::accept);
    }
}
