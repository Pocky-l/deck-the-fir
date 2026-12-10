package com.pockyl.deck_the_fir.client.actor;

/**
 * Carries the drawn pose after the wanted one, every channel on a damped spring of its own: nothing ever starts or stops at
 * once, the hips lead, the arms and the head come after and go a little past. One pose flows into any other from wherever
 * it is, so a scene can be cut at any moment without a jump.
 */
final class Springs {
    /** Beats a second and how fast the swing dies (1: no overshoot), by channel. */
    private static final float[] BEAT = new float[Rig.SIZE];
    private static final float[] DAMP = new float[Rig.SIZE];
    private static final float STEP = 1.0F / 120.0F;

    static {
        group(Rig.HIP_X, 3, 1.15F, 0.95F);
        group(Rig.BODY_P, 3, 1.05F, 0.92F);
        group(Rig.HEAD_P, 3, 1.1F, 0.85F);
        group(Rig.ARM_R, 4, 1.1F, 0.86F);
        group(Rig.LEG_R, 4, 0.95F, 1.0F);
        group(Rig.PLANT_R, 2, 1.6F, 1.0F);
        group(Rig.FOOT_RX, 4, 2.0F, 1.0F);
        group(Rig.HEEL, 1, 1.0F, 0.95F);
        group(Rig.SHRUG_R, 2, 1.1F, 0.9F);
        group(Rig.SQUASH, 1, 1.6F, 0.7F);
        group(Rig.TIP_P, 2, 0.8F, 1.0F);
        group(Rig.LOOK, 1, 1.0F, 1.0F);
        group(Rig.REACH_R, 2, 1.1F, 1.0F);
    }

    final Rig now = new Rig();
    private final float[] speed = new float[Rig.SIZE];

    private static void group(int from, int count, float beat, float damp) {
        for (int i = from; i < from + count; i++) {
            BEAT[i] = beat;
            DAMP[i] = damp;
        }
    }

    /** Follows {@code want} for {@code dt} seconds; {@code pace} over 1 follows it closer (a quick, crisp move). */
    void follow(Rig want, float dt, float pace) {
        int steps = Math.max(1, (int) Math.ceil(dt / STEP));
        float h = dt / steps;
        for (int i = 0; i < Rig.SIZE; i++) {
            float w = BEAT[i] * pace * 6.2832F;
            float x = now.v[i];
            float s = speed[i];
            for (int n = 0; n < steps; n++) {
                // Implicit in the speed, so a long frame cannot make it ring.
                s = (s + h * w * w * (want.v[i] - x)) / (1.0F + 2.0F * DAMP[i] * w * h + h * h * w * w);
                x += s * h;
            }
            now.v[i] = x;
            speed[i] = s;
        }
    }

    void kick(int channel, float amount) {
        speed[channel] += amount;
    }

    void snap(Rig to) {
        now.set(to);
        java.util.Arrays.fill(speed, 0.0F);
    }
}
