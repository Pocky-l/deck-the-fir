package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

/** The gestures scenes are made of: poses by name, and the ways from one posture into another. */
final class Moves {
    private Moves() {
    }

    /** 0 to 1 as {@code t} goes from {@code from} to {@code to}, gently at both ends. */
    static float ramp(float t, float from, float to) {
        float s = Figure.clamp((t - from) / (to - from), 0.0F, 1.0F);
        return s * s * (3.0F - 2.0F * s);
    }

    /** 0, up to 1 at {@code from}, down to 0 again after {@code to}, {@code soft} seconds each way. */
    static float during(float t, float from, float to, float soft) {
        return ramp(t, from - soft, from) * (1.0F - ramp(t, to, to + soft));
    }

    /** A wave of {@code beat} a second, -1 to 1. */
    static float wave(float t, float beat) {
        return (float) Math.sin(t * beat * 6.2832F);
    }

    // --- Arms -----------------------------------------------------------------------------------------------------------

    static void behindBack(Rig p) {
        p.arms(-34.0F, -11.0F);
    }

    /** Hands folded low before it. */
    static void folded(Rig p) {
        p.arms(34.0F, -15.0F);
    }

    /** Hands together before the chest, for joy or for warmth. */
    static void clasped(Rig p) {
        p.arms(56.0F, -18.0F);
    }

    /** One hand at its own mouth. */
    static void toFace(Rig p, boolean right) {
        if (right) {
            p.armR(97.0F, -25.0F);
        } else {
            p.armL(97.0F, -25.0F);
        }
    }

    static void reach(Actor a, Rig p, boolean right, Vector3f place) {
        if (right) {
            a.reachR(p, place);
        } else {
            a.reachL(p, place);
        }
    }

    // --- From one posture into another ---------------------------------------------------------------------------------

    /** Sits down, gets up, lies down, without hurry. */
    static final class Into implements Script.Step {
        private static final float LOOKS = 0.6F;
        private static final float SITS = 1.5F;
        private final Posture to;
        private Posture from;
        private float begun;

        Into(Posture to) {
            this.to = to;
        }

        @Override
        public boolean play(Actor a, Rig p, float t) {
            if (from == null) {
                from = a.posture;
            }
            if (from == to) {
                return true;
            }
            float s = t - begun;
            if (from == Posture.STAND) {
                // A look where it will sit, and down, the feet sliding out before it.
                if (s < LOOKS) {
                    p.body(9.0F, 0.0F, 0.0F).headOnly(20.0F, 26.0F, 0.0F).arms(-14.0F, 12.0F);
                    return false;
                }
                return sit(a, p, s - LOOKS, t);
            }
            if (from == Posture.SIT && to == Posture.STAND) {
                a.posture = Posture.STAND;
                a.posture.pose(p);
                if (s < 0.75F) {
                    p.body(16.0F, 0.0F, 0.0F).arms(-12.0F, 14.0F).head(6.0F, 0.0F, 0.0F);
                }
                return s > 1.3F;
            }
            return sit(a, p, s, t);
        }

        /** Sitting, or lying down from there; what comes after begins once it sits. */
        private boolean sit(Actor a, Rig p, float s, float t) {
            a.posture = from == Posture.SIT ? to : Posture.SIT;
            a.posture.pose(p);
            if (s < SITS) {
                return false;
            }
            from = a.posture;
            begun = t;
            return from == to;
        }
    }
}
