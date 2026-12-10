package com.pockyl.deck_the_fir.client.actor;

/**
 * A scene two figures play together: what binds their two scripts. Each plays its own part and waits for the other where
 * they must be together ({@link #meet}); either one called away ends it for both.
 */
final class Duet {
    /** A figure that waits longer than this (seconds) for the other gives the scene up. */
    private static final float PATIENCE = 15.0F;

    /** How far (pixels) apart the two are once it is over. */
    static final float APART = 21.0F;

    final Actor a;
    final Actor b;
    /** Where they meet, and the way from the first to the second, along the picture. */
    final float x;
    final float z;
    final float ux;
    final float uz;
    private int reachedA;
    private int reachedB;
    private boolean over;

    /** @param radius how far (pixels) from the trunk they meet */
    Duet(Actor a, Actor b, float radius) {
        this.a = a;
        this.b = b;
        Stage stage = a.stage;
        float[] spot = stage.meeting(b, radius);
        float far = Math.max(1.0F, (float) Math.hypot(spot[0], spot[1]));
        x = spot[0] / far * radius;
        z = spot[1] / far * radius;
        float[] across = stage.across();
        // Each on the side it comes from, so that they do not cross.
        float side = (b.x - a.x) * across[0] + (b.z - a.z) * across[1] < 0.0F ? -1.0F : 1.0F;
        ux = across[0] * side;
        uz = across[1] * side;
    }

    /** Where {@code actor} stands with {@code gap} pixels between the two. */
    float[] spot(Actor actor, float gap) {
        return spot(actor, gap, 0.0F);
    }

    /** The same with the pair turned by {@code degrees} about its middle. */
    float[] spot(Actor actor, float gap, float degrees) {
        double rad = Math.toRadians(degrees);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float half = actor == a ? -gap * 0.5F : gap * 0.5F;
        return new float[] {x + (ux * cos - uz * sin) * half, z + (ux * sin + uz * cos) * half};
    }

    /** The same, each {@code aside} pixels to its own right, so that their heads go past each other. */
    float[] past(Actor actor, float gap, float aside) {
        float[] at = spot(actor, gap);
        float way = actor == a ? aside : -aside;
        return new float[] {at[0] - uz * way, at[1] + ux * way};
    }

    /** Which way (degrees) {@code actor} faces to look along the line between the two. */
    float yaw(Actor actor) {
        float way = actor == a ? 1.0F : -1.0F;
        return (float) Math.toDegrees(Math.atan2(-ux * way, uz * way));
    }

    Actor other(Actor actor) {
        return actor == a ? b : a;
    }

    /** Waits until the other is at its {@code n}th meeting too. */
    Script.Step meet(int n) {
        return (actor, p, t) -> {
            Actor other = other(actor);
            if (actor == a) {
                reachedA = Math.max(reachedA, n);
            } else {
                reachedB = Math.max(reachedB, n);
            }
            actor.turnTo(other);
            actor.look(other.figure.face);
            if (t > PATIENCE) {
                end();
            }
            return over || Math.min(reachedA, reachedB) >= n;
        };
    }

    /** Starts the two parts. */
    void play(String name, Script first, Script second) {
        for (Script script : new Script[] {first, second}) {
            script.duet = this;
            // Standing, they step apart again, so that neither gets in the other's way after it.
            script.then((x, p, t) -> {
                if (x.posture.ground()) {
                    return true;
                }
                float[] to = spot(x, APART);
                x.goTo(to[0], to[1], Gait.SIDE);
                x.look(other(x).figure.face);
                return x.arrived() || t > 4.0F;
            });
        }
        a.start(first);
        b.start(second);
    }

    /** It is over for both, wherever they are in it. */
    void end() {
        if (over) {
            return;
        }
        over = true;
        for (Actor actor : new Actor[] {a, b}) {
            if (actor.script != null && actor.script.duet == this) {
                actor.script = null;
                actor.restFor = 0.4F;
                // Nobody stays turned to where the other was.
                actor.stop();
                actor.stage.faceRest(actor);
            }
        }
    }
}
