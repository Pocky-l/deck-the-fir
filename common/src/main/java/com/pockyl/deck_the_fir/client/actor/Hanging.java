package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

/**
 * An ornament hung, from the click to the look back at it: over to the branch with the eyes on it, and then by how high the
 * branch is, bowing to it, an arm's length out, on tiptoe at a second try, or, far over its head, thrown up to it.
 */
final class Hanging {
    /** Shoulder height of a standing figure, pixels. */
    private static final float SHOULDER = 20.6F;
    /** Pixels over the floor past which no stretching brings a hand near a hook: just over the top of a tree of three blocks. */
    static final float HIGH = 50.0F;

    private Hanging() {
    }

    static Script script(Actor a, Actor.Job job) {
        Vector3f hook = new Vector3f(job.hook().get());
        boolean quick = a.hurried() || a.sinceWork < 2.5F;
        Script s = new Script("hang");
        s.work = true;
        if (a.posture.ground()) {
            s.into(Posture.STAND);
        }
        float[] spot = a.stage.standFor(a, hook);
        float far = a.distance(spot[0], spot[1]);
        Gait gait = far < 9.0F ? Gait.SIDE : quick || far > 50.0F ? Gait.BRISK : Gait.WALK;
        boolean both = !quick && far > 24.0F;
        s.then((x, p, t) -> {
            // The eyes find the branch first.
            x.turnTo(hook);
            x.look(hook);
            x.propR = Actor.ORNAMENT;
            if (both) {
                // Carried in both hands.
                x.armSwing = 0.0F;
                p.arms(56.0F, -16.0F);
            } else {
                x.armSwing = 0.6F;
                p.armR(48.0F, -5.0F);
            }
            if (t > (quick ? 0.05F : 0.25F)) {
                x.goTo(spot[0], spot[1], gait);
            }
            return t > 0.4F && x.arrived() || t > 9.0F;
        });
        if (hook.y < SHOULDER + 6.5F) {
            near(s, hook, job, quick);
        } else if (hook.y > HIGH) {
            toss(s, hook, job, quick);
        } else {
            strain(s, hook, job, quick);
        }
        s.run(x -> {
            x.sinceWork = 0.0F;
            if (!x.hurried()) {
                x.start(after(x, hook));
            }
        });
        return s;
    }

    /** The hand lets go: the ornament is the tree's now. */
    private static void touch(Actor a, Actor.Job job) {
        if (a.job != job) {
            return;
        }
        a.job = null;
        a.propR = null;
        job.done().accept(new Vector3f(a.figure.handR));
        a.stage.hung(a, job.hook().get());
    }

    /** At its height or under it: bows as low as it needs to. */
    private static void near(Script s, Vector3f hook, Actor.Job job, boolean quick) {
        float low = Figure.clamp((SHOULDER - 2.0F - hook.y) / 12.0F, 0.0F, 1.0F);
        float touch = quick ? 0.6F : 0.95F + 0.2F * low;
        s.then((a, p, t) -> {
            a.turnTo(hook);
            a.look(job.hook().get());
            a.armSwing = 0.0F;
            if (quick) {
                a.brisk = 1.4F;
            }
            if (t < touch + 0.35F) {
                float lean = Figure.clamp((a.distance(hook.x, hook.z) - 9.0F) * 4.0F, 0.0F, 16.0F);
                p.hip(0.0F, -0.9F * low, 0.6F - 2.6F * low).body(lean + 34.0F * low, -10.0F, 0.0F).armL(-12.0F - 14.0F * low, 12.0F);
                a.reachR(p, job.hook().get());
            } else {
                // The hand stays by it a moment, then comes away.
                p.body(-2.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 8.0F).armR(38.0F, 0.0F);
            }
            if (a.script.passed(touch)) {
                touch(a, job);
            }
            return t > touch + (quick ? 0.4F : 0.9F);
        });
    }

    /** Over its head: up on the toes, not quite there; a breath; a leg lifted back, and there it is. */
    private static void strain(Script s, Vector3f hook, Actor.Job job, boolean quick) {
        if (!quick) {
            s.then((a, p, t) -> {
                a.turnTo(hook);
                a.look(job.hook().get());
                a.armSwing = 0.0F;
                if (t > 0.3F && t < 1.4F) {
                    stretch(a, p, job, 1.2F, 4.0F);
                } else if (t >= 1.4F) {
                    // Not quite: down again, a look at it with the head on one side.
                    p.body(-3.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 12.0F).armR(70.0F, 0.0F).armL(0.0F, 10.0F);
                }
                return t > 2.2F;
            });
        }
        float touch = quick ? 0.75F : 1.15F;
        s.then((a, p, t) -> {
            a.turnTo(hook);
            a.look(job.hook().get());
            a.armSwing = 0.0F;
            if (quick) {
                a.brisk = 1.3F;
            }
            if (t < touch + 0.4F) {
                stretch(a, p, job, 2.0F, 0.0F);
                // All of it goes into the one hand: a leg comes up behind, the other arm out.
                p.put(Rig.PLANT_L, 0.0F).legL(-30.0F, 5.0F).add(Rig.BODY_P, 5.0F);
            } else {
                p.body(1.0F, 0.0F, 0.0F).arms(8.0F, 12.0F).head(0.0F, 0.0F, 8.0F);
            }
            if (a.script.passed(touch)) {
                touch(a, job);
            }
            return t > touch + (quick ? 0.7F : 1.2F);
        });
    }

    /** Far over its head: the eyes up at it, a dip with the ornament low behind, and a soft throw from under, up on the toes after it. */
    private static void toss(Script s, Vector3f hook, Actor.Job job, boolean quick) {
        float dip = quick ? 0.35F : 0.95F;
        float go = dip + 0.2F;
        s.then((a, p, t) -> {
            a.turnTo(hook);
            a.look(job.hook().get());
            a.armSwing = 0.0F;
            a.brisk = quick ? 1.6F : 1.3F;
            if (t < dip - 0.4F) {
                // Takes aim.
                p.body(-3.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 6.0F).armR(58.0F, -2.0F).armL(6.0F, 10.0F);
            } else if (t < dip) {
                p.hip(0.0F, -1.2F, -0.4F).body(13.0F, 10.0F, 0.0F).armR(-34.0F, 5.0F).armL(22.0F, 12.0F).put(Rig.SQUASH, 0.965F);
            } else if (t < go + 0.35F) {
                a.brisk = 1.9F;
                p.hip(0.0F, 0.0F, 0.9F).body(-5.0F, -8.0F, -3.0F).armR(152.0F, 3.0F).armL(-10.0F, 24.0F).put(Rig.HEEL, 1.8F)
                        .put(Rig.SQUASH, 1.035F);
            } else {
                // Its hand still up, it sees it land.
                p.body(-5.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 7.0F).armR(64.0F, 8.0F).armL(4.0F, 10.0F);
            }
            if (a.script.passed(go)) {
                touch(a, job);
            }
            return t > go + (quick ? 0.6F : 1.5F);
        });
    }

    /** Stretched out to the hook, {@code miss} pixels short of it. */
    private static void stretch(Actor a, Rig p, Actor.Job job, float heel, float miss) {
        Vector3f at = new Vector3f(job.hook().get());
        at.y -= miss;
        p.hip(0.0F, 0.0F, 0.8F).body(4.0F, -9.0F, -5.0F).put(Rig.HEEL, heel).put(Rig.SQUASH, 1.03F).put(Rig.SHRUG_R, 1.2F).armL(4.0F, 34.0F);
        a.reachR(p, at);
    }

    // --- What comes after --------------------------------------------------------------------------------------------------

    /** Back a few steps to see it, and a quiet moment of being pleased with it. */
    private static Script after(Actor a, Vector3f hook) {
        Script s = new Script("after");
        s.work = true;
        float far = Math.max(1.0F, (float) Math.hypot(a.x, a.z));
        float out = Math.max(far, Math.min(Math.max(40.0F, a.stage.skirt + 14.0F), far + 8.0F)) / far;
        // Not into anybody.
        if (!a.stage.fits(a, new float[] {a.x * out, a.z * out})) {
            out = 1.0F;
        }
        float bx = a.x * out;
        float bz = a.z * out;
        s.go(x -> new float[] {bx, bz}, Gait.SIDE, (x, p, t) -> {
            x.turnTo(hook);
            x.look(hook);
            p.body(-3.0F, 0.0F, 0.0F);
        });
        switch (a.random.nextInt(3)) {
            case 0 -> Scenes.tilt(s, hook);
            case 1 -> Scenes.glad(s, hook);
            default -> Scenes.show(s, hook);
        }
        s.run(x -> {
            x.sinceWork = 0.0F;
        });
        return s;
    }
}
