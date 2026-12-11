package com.pockyl.deck_the_fir;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import org.slf4j.Logger;

import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeItem;

import java.nio.file.Path;

/** Constants and setup of the mod, the same on the client and the server. */
public final class DeckTheFir {
    public static final String MOD_ID = "deck_the_fir";
    public static final Logger LOGGER = LogUtils.getLogger();

    private DeckTheFir() {
    }

    @SuppressWarnings("removal")
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    /** Called during mod setup on both sides, with the loader's config folder. */
    public static void init(Path configDirectory) {
        FirStation.register();
    }

    /** The mod's items in the shared creative tab. */
    public static void fillTab(CreativeModeTab.Output output) {
        // The one that is crafted first, then the others from the smallest.
        output.accept(FirTreeItem.of(FirSize.MEDIUM));
        for (FirSize size : FirSize.values()) {
            if (size != FirSize.MEDIUM) {
                output.accept(FirTreeItem.of(size));
            }
        }
        output.accept(ModContent.STAR_TOPPER);
        ModContent.BAUBLES.forEach(output::accept);
    }
}
