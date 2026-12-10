package com.pockyl.deck_the_fir.client.actor;

/**
 * A way of walking.
 *
 * @param pace    pixels a second at the most
 * @param step    seconds a step takes
 * @param lift    how high (pixels) a foot comes off the ground
 * @param bounce  how much the body goes up and down with the steps
 * @param swing   how much the free arms swing
 * @param turns   whether it faces the way it goes (else it keeps facing what it looks at: side steps, steps back)
 */
record Gait(float pace, float step, float lift, float bounce, float swing, boolean turns) {
    static final Gait STROLL = new Gait(15.0F, 0.46F, 0.7F, 0.35F, 0.7F, true);
    static final Gait WALK = new Gait(21.0F, 0.4F, 0.9F, 0.45F, 0.8F, true);
    /** Somebody waits for it. */
    static final Gait BRISK = new Gait(31.0F, 0.31F, 1.1F, 0.6F, 0.9F, true);
    /** Out of somebody's way. */
    static final Gait STEP = new Gait(19.0F, 0.32F, 0.8F, 0.35F, 0.4F, false);
    static final Gait SIDE = new Gait(11.0F, 0.36F, 0.7F, 0.25F, 0.3F, false);
}
