package com.pockyl.deck_the_fir.tree;

import net.minecraft.util.StringRepresentable;

/** The blocks of a standing tree, bottom to top, as many as it is tall ({@link FirSize}). The stand block keeps the tree's state. */
public enum TreePart implements StringRepresentable {
    BASE("base", 0), MIDDLE("middle", 1), TOP("top", 2), FOURTH("fourth", 3), FIFTH("fifth", 4);

    private final String name;
    /** Blocks above the stand block. */
    public final int height;

    TreePart(String name, int height) {
        this.name = name;
        this.height = height;
    }

    /** The part {@code height} blocks above the stand block. */
    static TreePart at(int height) {
        return values()[height];
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
