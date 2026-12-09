package com.pockyl.deck_the_fir.tree;

import net.minecraft.util.StringRepresentable;

/** The three blocks of a standing tree, bottom to top. The stand block keeps the tree's state. */
public enum TreePart implements StringRepresentable {
    BASE("base", 0), MIDDLE("middle", 1), TOP("top", 2);

    private final String name;
    /** Blocks above the stand block. */
    public final int height;

    TreePart(String name, int height) {
        this.name = name;
        this.height = height;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
