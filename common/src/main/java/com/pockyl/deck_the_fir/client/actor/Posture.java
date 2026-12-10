package com.pockyl.deck_the_fir.client.actor;

/** How a figure rests between its scenes: the pose everything it does there grows out of and comes back to. */
enum Posture {
    STAND,
    /** On the ground, legs out before it, leaning on its hands. */
    SIT,
    /** On its back, arms out. */
    BACK;

    boolean ground() {
        return this != STAND;
    }

    void pose(Rig p) {
        p.rest();
        switch (this) {
            case SIT -> p.hip(0.0F, -10.0F, 0.0F).body(-7.0F, 0.0F, 0.0F).legs(86.0F, 10.0F).plant(0.0F, 0.0F).feet(2.0F, 9.0F)
                    .arms(-20.0F, 11.0F);
            case BACK -> p.hip(0.0F, -9.9F, 0.0F).put(Rig.TIP_P, -90.0F).plant(0.0F, 0.0F).legs(1.0F, 6.0F).arms(2.0F, 42.0F)
                    .head(8.0F, 0.0F, 0.0F).put(Rig.LOOK, 0.35F);
            default -> {
            }
        }
    }
}
