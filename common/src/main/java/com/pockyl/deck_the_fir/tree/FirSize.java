package com.pockyl.deck_the_fir.tree;

/**
 * How tall a fir stands: one block (a table) to five (a hall), {@link #MEDIUM} being the one that is crafted. Bone meal makes
 * it a size taller, shears a size shorter. Each size grows by numbers of its own ({@link Habit}), never as a scaled picture: a
 * little tree has fewer tiers, limbs and hooks, a big one more, and needles and ornaments stay as large as they are.
 */
public enum FirSize {
    TINY(1, 40, new Habit(14.2F, 0.9F, 4.3F, 1.2F, 0.9F, 5.8F, 0.4F, 3.6F, 2.5F, 0.6F, 6.5F, 2.5F, 5.8F, 2.2F, 0.75F, 0.5F, 4.0F, 4.0F, 5, 5.0F,
            0.0F, 0.0F, 8.5F, 12.0F, 100.0F)),
    SMALL(2, 110, new Habit(28.0F, 2.4F, 8.0F, 2.4F, 1.3F, 10.3F, 1.2F, 5.4F, 3.7F, 1.3F, 8.0F, 3.0F, 8.4F, 3.0F, 1.0F, 0.75F, 7.0F, 7.0F, 7, 7.0F,
            0.3F, 0.7F, 8.5F, 12.0F, 100.0F)),
    /** The numbers every tree standing in a world grew by: changing any of them changes those trees. */
    MEDIUM(3, 301, new Habit(43.0F, 4.0F, 12.5F, 4.0F, 1.5F, 13.5F, 2.0F, 6.5F, 4.1F, 1.5F, 9.0F, 4.0F, 12.0F, 3.5F, 1.5F, 1.0F, 11.0F, 9.0F, 9, 9.0F,
            0.5F, 0.85F, 8.5F, 12.0F, 100.0F)),
    TALL(4, 300, new Habit(58.5F, 4.0F, 16.0F, 4.0F, 1.5F, 15.5F, 2.0F, 7.0F, 5.0F, 1.9F, 10.0F, 5.0F, 13.0F, 3.5F, 2.0F, 1.0F, 14.0F, 9.0F, 9, 9.0F,
            0.6F, 0.88F, 8.5F, 12.5F, 20.0F)),
    GRAND(5, 360, new Habit(73.5F, 4.5F, 19.5F, 4.0F, 1.5F, 16.5F, 2.0F, 7.5F, 5.6F, 2.2F, 11.0F, 6.0F, 14.0F, 3.5F, 2.5F, 1.0F, 16.0F, 9.0F, 9, 9.0F,
            0.65F, 0.9F, 9.0F, 13.0F, 21.0F));

    /** The fewest and the most blocks a fir is tall. */
    public static final int LEAST = 1;
    public static final int MOST = 5;

    /** Blocks tall. */
    public final int blocks;
    /** The most hooks such a tree can have: the station holds a node for each. */
    public final int maxHooks;
    final Habit habit;

    FirSize(int blocks, int maxHooks, Habit habit) {
        this.blocks = blocks;
        this.maxHooks = maxHooks;
        this.habit = habit;
    }

    /** The size {@code blocks} blocks tall, the nearest there is. */
    public static FirSize of(int blocks) {
        return values()[Math.max(LEAST, Math.min(MOST, blocks)) - 1];
    }

    /** Model pixels to the ceiling of the tree's top block. */
    public float pixels() {
        return blocks * 16.0F;
    }

    /** Pixels the needles and what hangs on them reach out from the trunk, at most. */
    public float reach() {
        return (habit.spread + habit.spreadMore + habit.beyond) * 1.2F + 3.0F;
    }

    /** Pixels up from the floor that nothing hangs lower than: the rim of the stand. */
    public float stand() {
        return this == TINY ? 4.0F : this == SMALL ? 5.5F : 7.0F;
    }

    /** How large a star on the top is, of what it is on a medium tree: on a little one that star would be half the tree. */
    public float topper() {
        return this == TINY ? 0.55F : this == SMALL ? 0.75F : 1.0F;
    }

    /** How many times as much winds round the tree as round a medium one: longer garlands for a taller tree. */
    public float windings() {
        return 0.25F + 0.25F * blocks;
    }

    /**
     * How a tree of one size grows, model pixels: what is {@code ...More} is the most its seed adds.
     *
     * @param height     the tip's height
     * @param spread     how far the crown spreads at its foot
     * @param beyond     how much further than the cone a limb reaches at any height
     * @param start      the lowest tier's height
     * @param crownUnder how far under the tip the highest tier may be
     * @param gap        between two tiers at the foot; {@code gapLess} less at the top
     * @param limbs      limbs to a tier at the foot; {@code limbsLess} fewer at the top
     * @param lowestEnd  how low a limb's end may hang: an ornament under it keeps clear of the floor
     * @param shortest   the shortest limb
     * @param trunk      half the trunk's thickness, {@code waist} above {@code waistUnder} pixels under the tip
     * @param leader     how long the shoot at the tip is
     * @param shoots     how wide a needle card is at most (odd)
     * @param body       how wide the dark inner sprigs' cards are
     * @param narrowAt   from this share of the crown up the cards are two pixels narrower, from {@code narrowerAt} four
     * @param twigFrom   limbs from this long have a twig, from {@code twigsFrom} two, from {@code manyFrom} three
     */
    record Habit(float height, float heightMore, float spread, float spreadMore, float beyond, float start, float startMore, float crownUnder,
            float gap, float gapLess, float limbs, float limbsLess, float lowestEnd, float shortest, float trunk, float waist, float waistUnder,
            float leader, int shoots, float body, float narrowAt, float narrowerAt, float twigFrom, float twigsFrom, float manyFrom) {
    }
}
