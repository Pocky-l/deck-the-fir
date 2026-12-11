package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import static com.pockyl.deck_the_fir.client.actor.Moves.ramp;
import static com.pockyl.deck_the_fir.client.actor.Moves.wave;

/** The quiet scenes two figures play together: a hug, a pat on the head, a cookie shared, a head on a shoulder. */
final class Duets {
    private static final Map<String, Consumer<Actor[]>> ALL = Map.ofEntries(
            Map.entry("hug", pair -> hug(pair[0], pair[1])),
            Map.entry("pat", pair -> pat(pair[0], pair[1])),
            Map.entry("five", pair -> five(pair[0], pair[1])),
            Map.entry("hands", pair -> hands(pair[0], pair[1])),
            Map.entry("waltz", pair -> waltz(pair[0], pair[1])),
            Map.entry("point", pair -> point(pair[0], pair[1])),
            Map.entry("nestle", pair -> nestle(pair[0], pair[1])),
            Map.entry("share", pair -> share(pair[0], pair[1])),
            Map.entry("sing", pair -> sing(pair[0], pair[1])),
            Map.entry("lean", pair -> lean(pair[0], pair[1])),
            Map.entry("wish", pair -> wish(pair[0], pair[1])),
            Map.entry("hello", pair -> hello(pair[0], pair[1])),
            Map.entry("glances", pair -> glances(pair[0], pair[1], false)),
            Map.entry("stroll", pair -> stroll(pair[0], pair[1])),
            Map.entry("nuzzle", pair -> nuzzle(pair[0], pair[1])),
            Map.entry("boop", pair -> boop(pair[0], pair[1])),
            Map.entry("peep", pair -> glances(pair[0], pair[1], true)),
            Map.entry("holding", pair -> holding(pair[0], pair[1])),
            Map.entry("whisper", pair -> whisper(pair[0], pair[1])));
    /** For an ornament just hung; the first figure is the one who praises. */
    static final List<String> PRAISE = List.of("pat", "five", "hug");
    static final List<String> STANDING = List.of("hands", "pat", "glances", "hug", "stroll", "point", "nuzzle", "waltz", "boop");
    static final List<String> SEATED = List.of("holding", "nestle", "share", "peep", "sing", "lean", "whisper", "wish");
    /** How far from the trunk they meet, pixels. */
    private static final float AT = 38.0F;

    private Duets() {
    }

    /** The scene of a turn at a tree out of {@code kinds}: every one has its turn, in another order each time round. */
    static String choose(List<String> kinds, long seed, long turn) {
        List<String> from = new ArrayList<>(kinds);
        Collections.shuffle(from, new Random(seed ^ Math.floorDiv(turn, from.size()) * 0x9E3779B97F4A7C15L));
        return from.get((int) Math.floorMod(turn, (long) from.size()));
    }

    static boolean start(String name, Actor a, Actor b) {
        Consumer<Actor[]> scene = ALL.get(name);
        if (scene == null) {
            return false;
        }
        scene.accept(new Actor[] {a, b});
        return true;
    }

    /** Up, over to its place {@code gap} pixels from the other, and turned to them. */
    private static Script gather(Duet d, String name, float gap) {
        return new Script(name).into(Posture.STAND)
                .play(0.5F, (x, p, t) -> x.look(d.other(x).figure.face))
                .go(x -> d.spot(x, gap), Gait.WALK, (x, p, t) -> {
                    x.turnTo(d.other(x));
                    x.look(d.other(x).figure.face);
                }).then(d.meet(1));
    }

    /** Straight at the other. */
    private static void face(Duet d, Actor x) {
        x.turnTo(d.other(x));
        x.look(d.other(x).figure.face);
    }

    /** At the other, turned out a little towards who looks on, as on a stage: so both faces are seen. */
    private static void open(Duet d, Actor x) {
        Actor o = d.other(x);
        Vector3f eye = x.stage.eye;
        float length = Math.max(1.0F, (float) Math.hypot(eye.x, eye.z));
        float out = x.distance(o.x, o.z) * 0.45F;
        x.turnTo(o.x + eye.x / length * out, o.z + eye.z / length * out);
        x.look(o.figure.face);
    }

    /** Half towards the tree, half towards who looks on: both the same way. */
    private static void outward(Actor x) {
        Stage stage = x.stage;
        float length = Math.max(1.0F, (float) Math.hypot(stage.eye.x, stage.eye.z));
        x.turnTo(x.x * 0.4F + stage.eye.x / length * 30.0F, x.z * 0.4F + stage.eye.z / length * 30.0F);
    }

    /** 1 with {@code o} to the right of {@code x}, -1 to its left. */
    private static float rightOf(Actor x, Actor o) {
        float rad = x.yaw * (float) Math.PI / 180.0F;
        return (o.x - x.x) * -(float) Math.cos(rad) + (o.z - x.z) * -(float) Math.sin(rad) > 0.0F ? 1.0F : -1.0F;
    }

    private static void heart(Actor x, Actor o) {
        x.stage.world.puff("heart", new Vector3f(x.figure.headTop).lerp(o.figure.headTop, 0.5F));
    }

    /** A last moment of being glad of each other, a step apart again. */
    private static void part(Duet d, Script s) {
        s.go(x -> d.spot(x, Duet.APART), Gait.SIDE, (x, p, t) -> face(d, x));
        s.play(1.8F, (x, p, t) -> {
            open(d, x);
            p.head(0.0F, 0.0F, x == d.a ? 9.0F : -9.0F);
            if (x == d.a) {
                Moves.behindBack(p);
            } else {
                Moves.folded(p);
            }
        });
    }

    // --- The hug ------------------------------------------------------------------------------------------------------------

    /** Both open their arms, come close, and stay so for a while, swaying. */
    private static void hug(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        float close = 8.6F;
        Script[] both = {gather(d, "hug", 20.0F), gather(d, "hug", 20.0F)};
        for (Script s : both) {
            s.play(1.1F, (x, p, t) -> {
                face(d, x);
                x.armSwing = 0.0F;
                p.arms(62.0F * ramp(t, 0.0F, 0.6F), 34.0F).head(0.0F, 0.0F, x == d.a ? 8.0F : -8.0F);
            }).go(x -> d.past(x, close, 1.0F), Gait.SIDE, (x, p, t) -> {
                x.turnYaw(d.yaw(x));
                x.armSwing = 0.0F;
                p.arms(x == d.a ? 84.0F : 58.0F, 26.0F);
            }).then((x, p, t) -> {
                p.arms(x == d.a ? 84.0F : 58.0F, 18.0F);
                boolean over = d.meet(2).play(x, p, t);
                x.turnYaw(d.yaw(x));
                return over;
            }).play(5.4F, (x, p, t) -> {
                // Held: one's arms over the shoulders, the other's round the waist, each head past the other's.
                x.turnYaw(d.yaw(x));
                x.armSwing = 0.0F;
                float sway = wave(t, 0.26F) * ramp(t, 0.5F, 1.5F) * (x == d.a ? 1.0F : -1.0F);
                p.hip(0.8F + sway * 0.6F, 0.0F, 0.0F).body(2.0F, 0.0F, 1.5F + sway * 2.0F).headOnly(4.0F, -12.0F, 8.0F);
                if (x == d.a) {
                    p.arms(82.0F, 22.0F);
                } else {
                    p.arms(58.0F, 12.0F);
                }
                if (x == d.a && (s.passed(0.8F) || s.passed(2.8F))) {
                    heart(x, d.other(x));
                }
            });
            part(d, s);
        }
        d.play("hug", both[0], both[1]);
    }

    // --- A pat on the head -------------------------------------------------------------------------------------------------

    /** Well done: one bows its head, the other strokes it slowly, and the head goes with the hand. */
    private static void pat(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script sa = gather(d, "pat", 11.8F);
        Script sb = gather(d, "pat", 11.8F);
        sb.play(5.6F, (x, p, t) -> {
            // Eyes down, shoulders up, and the head goes with the hand.
            float stroke = wave(t - 1.2F, 0.5F) * ramp(t, 1.0F, 1.6F) * (1.0F - ramp(t, 4.4F, 5.0F));
            float bow = ramp(t, 0.2F, 1.0F) * (1.0F - ramp(t, 4.8F, 5.6F));
            x.armSwing = 0.0F;
            open(d, x);
            p.hip(0.0F, -1.6F * bow, -0.6F * bow).body(8.0F * bow, 0.0F, stroke * 2.0F);
            Moves.folded(p);
            p.headOnly(15.0F * bow, 0.0F, stroke * 6.0F).shrug(0.9F * bow);
            if (sb.passed(1.8F) || sb.passed(3.8F)) {
                x.stage.world.puff("heart", x.figure.headTop);
            }
        });
        sa.play(5.6F, (x, p, t) -> {
            open(d, x);
            x.armSwing = 0.0F;
            Actor o = d.b;
            p.armL(-26.0F, -8.0F).head(0.0F, 0.0F, 8.0F);
            p.body(5.0F, -10.0F, 0.0F).put(Rig.HEEL, 2.0F).put(Rig.SHRUG_R, 1.2F);
            if (t < 4.7F) {
                // To and fro over the crown.
                float stroke = t > 1.2F ? wave(t - 1.2F, 0.5F) : 0.0F;
                float rad = o.yaw * (float) Math.PI / 180.0F;
                x.reachR(p, new Vector3f(o.figure.headTop).add(-(float) Math.cos(rad) * stroke * 1.8F, 3.4F, -(float) Math.sin(rad) * stroke * 1.8F));
                x.look(o.figure.headTop);
            }
        });
        for (Script s : new Script[] {sa, sb}) {
            s.go(x -> d.spot(x, 16.0F), Gait.SIDE, (x, p, t) -> open(d, x));
        }
        sb.play(1.8F, (x, p, t) -> {
            open(d, x);
            Moves.clasped(p);
            p.head(0.0F, 0.0F, 9.0F);
        });
        sa.play(1.8F, (x, p, t) -> {
            open(d, x);
            Moves.behindBack(p);
            p.head(0.0F, 0.0F, -7.0F);
        });
        d.play("pat", sa, sb);
    }

    // --- Hand to hand --------------------------------------------------------------------------------------------------------

    /** A quiet five: the two palms meet and stay so for a moment. */
    private static void five(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = {gather(d, "five", 16.0F), gather(d, "five", 16.0F)};
        for (Script s : both) {
            s.play(2.8F, (x, p, t) -> {
                face(d, x);
                x.armSwing = 0.0F;
                p.armL(-4.0F, 8.0F).head(0.0F, 0.0F, x == d.a ? 7.0F : -7.0F);
                if (t > 0.3F && t < 2.1F) {
                    x.reachR(p, new Vector3f(d.x, 23.0F, d.z));
                    p.put(Rig.HEEL, 0.7F);
                }
                if (s.passed(1.1F) && x == d.a) {
                    x.stage.world.puff("spark", new Vector3f(d.x, 24.0F, d.z));
                    x.stage.world.sound("clap", x.figure.handR);
                }
            });
            part(d, s);
        }
        d.play("five", both[0], both[1]);
    }

    /** Hand in hand, side by side, looking at the tree and at each other. */
    private static void hands(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = {gather(d, "hands", 13.0F), gather(d, "hands", 13.0F)};
        for (Script s : both) {
            s.play(7.6F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                x.look(t < 1.4F || t > 5.2F ? o.figure.face : new Vector3f(0.0F, x.stage.height, 0.0F));
                float sway = wave(t, 0.28F) * ramp(t, 1.2F, 2.2F);
                // Both lean the same way in the picture.
                float side = rightOf(x, o) * (x == d.a ? 1.0F : -1.0F);
                p.hip(side * sway * 0.9F, 0.0F, 0.0F).body(0.0F, 0.0F, side * sway * 3.5F).head(0.0F, 0.0F, rightOf(x, o) * 6.0F);
                if (t > 0.7F && t < 7.0F) {
                    Moves.reach(x, p, rightOf(x, o) > 0.0F, new Vector3f((x.x + o.x) * 0.5F, 12.5F + 0.6F * sway, (x.z + o.z) * 0.5F));
                }
                if (x == d.a && (s.passed(1.4F) || s.passed(5.4F))) {
                    heart(x, o);
                }
            });
        }
        d.play("hands", both[0], both[1]);
    }

    /** Both hands in the other's, and once round, slowly, to a tune. */
    private static void waltz(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT + 2.0F);
        float gap = 14.5F;
        Script[] both = {gather(d, "waltz", gap), gather(d, "waltz", gap)};
        for (Script s : both) {
            s.play(1.2F, (x, p, t) -> {
                face(d, x);
                holdBoth(d, x, p, 17.0F);
            }).play(9.5F, (x, p, t) -> {
                float turn = 360.0F * ramp(t, 0.0F, 9.5F);
                float[] at = d.spot(x, gap, turn);
                x.carryTo(at[0], at[1]);
                face(d, x);
                float sway = wave(t, 0.3F) * (x == d.a ? 1.0F : -1.0F);
                holdBoth(d, x, p, 17.0F);
                p.hip(sway * 0.6F, 0.0F, 0.0F).body(-2.0F, 0.0F, sway * 3.0F).head(0.0F, 0.0F, sway * 7.0F);
                if (x == d.a && (s.passed(1.0F) || s.passed(4.0F) || s.passed(7.0F))) {
                    x.stage.world.puff("note", new Vector3f(d.x, 34.0F, d.z));
                }
            });
            part(d, s);
        }
        d.play("waltz", both[0], both[1]);
    }

    private static void holdBoth(Duet d, Actor x, Rig p, float height) {
        x.armSwing = 0.0F;
        float rad = x.yaw * (float) Math.PI / 180.0F;
        float rx = -(float) Math.cos(rad) * 4.6F;
        float rz = -(float) Math.sin(rad) * 4.6F;
        x.reachR(p, new Vector3f(d.x + rx, height, d.z + rz));
        x.reachL(p, new Vector3f(d.x - rx, height, d.z - rz));
    }

    /** The first sight of each other at the tree: a wave across it. */
    private static void hello(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = {new Script("hello"), new Script("hello")};
        for (Script s : both) {
            s.play(4.2F, (x, p, t) -> {
                float late = x == d.a ? 0.0F : 0.7F;
                if (x.posture == Posture.STAND) {
                    x.turnTo(d.other(x));
                }
                x.look(d.other(x).figure.face);
                x.armSwing = 0.0F;
                if (t > 0.4F + late && t < 2.7F + late) {
                    p.armR(8.0F, 136.0F + 11.0F * wave(t, 0.8F)).body(0.0F, 0.0F, -3.0F);
                }
                p.head(0.0F, 0.0F, x == d.a ? 8.0F : -8.0F);
            });
        }
        d.play("hello", both[0], both[1]);
    }

    /** A look at the other, who just then looks elsewhere; the other way about; and then the eyes meet, and both are shy. */
    private static void glances(Actor a, Actor b, boolean sitting) {
        Duet d = new Duet(a, b, AT);
        Script[] both = sitting ? besides(d, "peep", 13.5F) : new Script[] {gather(d, "glances", 15.0F), gather(d, "glances", 15.0F)};
        for (Script s : both) {
            s.play(9.6F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                boolean first = x == d.a;
                boolean looks = first ? t > 0.8F && t < 2.5F || t > 5.4F && t < 7.2F : t > 2.8F && t < 4.5F || t > 5.8F && t < 7.4F;
                boolean shy = t > (first ? 7.2F : 7.4F) && t < 9.0F;
                float[] toes = x.beside(10.0F, rightOf(x, o) * -3.0F);
                x.look(looks || t >= 9.0F ? o.figure.face : shy ? new Vector3f(toes[0], 2.0F, toes[1]) : new Vector3f(0.0F, x.stage.height * 0.75F, 0.0F));
                float to = rightOf(x, o);
                if (sitting) {
                    p.arms(46.0F, -12.0F);
                } else if (shy) {
                    Moves.folded(p);
                    p.hip(0.8F * wave(t, 0.5F), 0.0F, 0.0F);
                } else {
                    Moves.behindBack(p);
                }
                p.shrug(shy ? 1.0F : 0.0F).head(0.0F, 0.0F, to * (looks ? -5.0F : shy ? 8.0F : 0.0F));
                if (first && s.passed(6.6F)) {
                    heart(x, o);
                }
            });
        }
        d.play(sitting ? "peep" : "glances", both[0], both[1]);
    }

    /** Hand in hand, a slow walk along the tree and back. */
    private static void stroll(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Stage stage = a.stage;
        float from = Stage.angle(d.x, d.z);
        float off = Actor.wrap(from - stage.eyeAngle());
        float side = off < 0.0F ? -1.0F : 1.0F;
        // Between a little before the tree and a little behind it, as it is seen.
        float front = stage.eyeAngle() + side * 80.0F;
        float back = stage.eyeAngle() + side * 128.0F;
        boolean toBack = Math.abs(off) < 104.0F;
        float one = toBack ? back : front;
        float two = toBack ? front : back;
        // Who is nearer to the tree goes on the inside.
        boolean inner = Math.hypot(a.x, a.z) < Math.hypot(b.x, b.z);
        Script[] both = {new Script("stroll"), new Script("stroll")};
        for (int i = 0; i < 2; i++) {
            Script s = both[i];
            float radius = ((i == 0) == inner ? 32.5F : 45.5F) + Math.max(0.0F, stage.skirt - 22.0F);
            s.into(Posture.STAND).go(x -> Stage.round(from, radius), Gait.WALK, (x, p, t) -> x.look(d.other(x).figure.face)).then(d.meet(1));
            s.play(1.3F, (x, p, t) -> {
                face(d, x);
                takeHand(d, x, p, 13.5F);
            });
            along(d, s, from, one, radius, 2);
            s.play(3.4F, (x, p, t) -> {
                outward(x);
                x.look(t > 0.9F && t < 2.6F ? d.other(x).figure.face : new Vector3f(0.0F, x.stage.height, 0.0F));
                takeHand(d, x, p, 12.5F);
                p.head(0.0F, 0.0F, rightOf(x, d.other(x)) * 7.0F);
                if (x == d.a && s.passed(1.8F)) {
                    heart(x, d.other(x));
                }
            });
            along(d, s, one, two, radius, 3);
            s.play(1.6F, (x, p, t) -> {
                open(d, x);
                takeHand(d, x, p, 13.0F);
                p.head(0.0F, 0.0F, x == d.a ? 8.0F : -8.0F);
            });
        }
        d.play("stroll", both[0], both[1]);
    }

    /** Both at one pace round the tree from {@code from} to {@code to}, degrees. */
    private static void along(Duet d, Script s, float from, float to, float radius, int meet) {
        float turn = Actor.wrap(to - from);
        float seconds = Math.max(1.2F, (float) Math.toRadians(Math.abs(turn)) * 39.0F / 11.0F);
        s.play(seconds, (x, p, t) -> {
            float way = (t + 0.45F) / seconds;
            float[] at = Stage.round(from + turn * Math.min(1.0F, way), radius);
            x.goTo(at[0], at[1], Gait.STROLL);
            x.turnYaw(heading(from + turn * Math.min(1.0F, t / seconds), turn));
            x.armSwing = 0.5F;
            boolean looks = x == d.a ? t > seconds * 0.2F && t < seconds * 0.5F : t > seconds * 0.4F && t < seconds * 0.75F;
            x.look(looks ? d.other(x).figure.face : new Vector3f(0.0F, x.stage.height * 0.7F, 0.0F));
            takeHand(d, x, p, 12.5F);
        }).then(d.meet(meet));
    }

    /** Which way one faces that goes round the tree at {@code at} degrees. */
    private static float heading(float at, float turn) {
        float way = at + (turn > 0.0F ? 90.0F : -90.0F);
        return Actor.wrap(way - 90.0F);
    }

    /** The hand next to the other in theirs, at {@code height}. */
    private static void takeHand(Duet d, Actor x, Rig p, float height) {
        Actor o = d.other(x);
        Moves.reach(x, p, rightOf(x, o) > 0.0F, new Vector3f((x.x + o.x) * 0.5F, height, (x.z + o.z) * 0.5F));
    }

    /** Both hands in the other's, forehead to forehead, the eyes down. */
    private static void nuzzle(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = {gather(d, "nuzzle", 14.0F), gather(d, "nuzzle", 14.0F)};
        for (Script s : both) {
            s.go(x -> d.spot(x, 12.6F), Gait.SIDE, (x, p, t) -> {
                face(d, x);
                holdBoth(d, x, p, 14.0F);
            }).then(d.meet(2)).play(5.4F, (x, p, t) -> {
                face(d, x);
                holdBoth(d, x, p, 14.0F);
                float in = ramp(t, 0.4F, 1.8F) * (1.0F - ramp(t, 4.4F, 5.4F));
                float sway = wave(t, 0.2F) * in * (x == d.a ? 1.0F : -1.0F);
                p.body(3.0F * in, 0.0F, sway * 2.0F).headOnly(17.0F * in, 0.0F, sway * 3.0F);
                if (x == d.a && (s.passed(2.0F) || s.passed(4.0F))) {
                    heart(x, d.other(x));
                }
            });
            part(d, s);
        }
        d.play("nuzzle", both[0], both[1]);
    }

    /** A finger on the tip of the other's nose, very gently. */
    private static void boop(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script sa = gather(d, "boop", 15.0F);
        Script sb = gather(d, "boop", 15.0F);
        sa.play(3.4F, (x, p, t) -> {
            face(d, x);
            x.armSwing = 0.0F;
            p.armL(-28.0F, -8.0F).body(5.0F, -6.0F, 0.0F).head(0.0F, 0.0F, 9.0F);
            if (t > 0.5F && t < 1.9F) {
                x.reachR(p, new Vector3f(d.b.figure.face).lerp(x.figure.face, 0.25F));
            }
            if (sa.passed(1.5F)) {
                x.stage.world.puff("spark", d.b.figure.face);
            }
        });
        sb.play(3.4F, (x, p, t) -> {
            face(d, x);
            x.armSwing = 0.0F;
            Moves.behindBack(p);
            p.head(0.0F, 0.0F, t < 1.5F ? 0.0F : -10.0F);
            if (t > 1.5F) {
                // Surprised, and then a giggle behind the hands.
                p.add(Rig.HEAD_P, -7.0F * (1.0F - ramp(t, 1.8F, 2.6F)));
                if (t > 2.0F) {
                    Moves.clasped(p);
                    p.shrug(1.0F + 0.4F * wave(t, 1.4F));
                }
            }
            if (sb.passed(2.4F)) {
                x.stage.world.puff("heart", x.figure.headTop);
            }
        });
        part(d, sa);
        part(d, sb);
        d.play("boop", sa, sb);
    }

    // --- Side by side ---------------------------------------------------------------------------------------------------------

    /** Both sit down next to each other, {@code gap} pixels apart; one who sits already stays. */
    private static Script[] besides(Duet d, String name, float gap) {
        Actor a = d.a;
        Actor b = d.b;
        boolean sits = b.posture == Posture.SIT;
        boolean stays = false;
        float[] ats = d.spot(a, gap);
        float[] bts = d.spot(b, gap);
        if (sits) {
            // On the side it comes from, along the picture.
            float side = (a.x - b.x) * d.ux + (a.z - b.z) * d.uz < 0.0F ? -1.0F : 1.0F;
            bts = new float[] {b.x, b.z};
            ats = new float[] {b.x + d.ux * side * gap, b.z + d.uz * side * gap};
            if (Math.hypot(ats[0], ats[1]) < b.stage.skirt + 7.0F) {
                // Not in the branches.
                ats = new float[] {b.x - d.ux * side * gap, b.z - d.uz * side * gap};
            }
            stays = a.posture == Posture.SIT && Math.abs(a.distance(b.x, b.z) - gap) < 4.5F;
        }
        float[][] spots = {ats, bts};
        Script[] both = {new Script(name), new Script(name)};
        for (int i = 0; i < 2; i++) {
            float[] at = spots[i];
            if (i == 0 && !stays && sits && a.posture == Posture.SIT && a.distance(at[0], at[1]) < 22.0F) {
                scoot(both[i], at, d);
            } else if (i == 0 ? !stays : !sits) {
                both[i].into(Posture.STAND).go(x -> at, Gait.WALK, (x, p, t) -> x.look(d.other(x).figure.face)).play(0.7F, (x, p, t) -> {
                    outward(x);
                    x.look(d.other(x).figure.face);
                }).into(Posture.SIT);
            }
            both[i].then((x, p, t) -> {
                outward(x);
                boolean over = d.meet(1).play(x, p, t);
                outward(x);
                return over;
            });
        }
        return both;
    }

    /** Over the ground to {@code to} as it sits, a little at a time. */
    private static void scoot(Script s, float[] to, Duet d) {
        float[] before = new float[1];
        s.then((x, p, t) -> {
            float dt = Math.max(0.0F, t - before[0]);
            before[0] = t;
            float left = x.distance(to[0], to[1]);
            if (left < 0.5F || t > 7.0F) {
                return true;
            }
            x.look(d.other(x).figure.face);
            float go = 0.5F + 0.5F * wave(t, 1.0F);
            float by = Math.min(left, 10.0F * go * dt) / left;
            x.push((to[0] - x.x) * by, (to[1] - x.z) * by);
            p.add(Rig.HIP_Y, 0.5F * go).head(0.0F, 0.0F, rightOf(x, d.other(x)) * 5.0F * go);
            return false;
        });
    }

    /** Hand in hand, a head on a shoulder, and both look up at the tree. */
    private static void nestle(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "nestle", 13.5F);
        for (Script s : both) {
            s.play(8.0F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                float side = rightOf(x, o);
                x.look(t < 1.2F || t > 7.2F ? o.figure.face : new Vector3f(0.0F, x.stage.height, 0.0F));
                float in = ramp(t, 1.0F, 2.4F) * (1.0F - ramp(t, 7.0F, 8.0F));
                p.body(-6.0F, 0.0F, side * (x == d.b ? 7.0F : 3.0F) * in + side * wave(t, 0.2F)).head(0.0F, 0.0F, side * (x == d.b ? 12.0F : 5.0F) * in);
                if (t > 1.0F && t < 7.2F) {
                    Moves.reach(x, p, side > 0.0F, new Vector3f((x.x + o.x) * 0.5F, 4.0F, (x.z + o.z) * 0.5F).add(ahead(x, 3.0F)));
                }
                if (x == d.a && (s.passed(2.4F) || s.passed(5.4F))) {
                    heart(x, o);
                }
            });
        }
        d.play("nestle", both[0], both[1]);
    }

    /** Next to each other with their hands together between them; a look at each other, one at the tree. */
    private static void holding(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "holding", 13.5F);
        for (Script s : both) {
            s.play(10.0F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                float side = rightOf(x, o);
                boolean looks = x == d.a ? t < 2.6F || t > 5.0F && t < 7.6F : t > 1.0F && t < 3.2F || t > 5.8F && t < 8.2F;
                x.look(looks ? o.figure.face : new Vector3f(0.0F, x.stage.height, 0.0F));
                if (t > 0.8F && t < 9.3F) {
                    Vector3f between = new Vector3f((x.x + o.x) * 0.5F, 4.0F, (x.z + o.z) * 0.5F);
                    Moves.reach(x, p, side > 0.0F, between.add(ahead(x, 3.0F).add(ahead(o, 3.0F)).mul(0.5F)));
                }
                float in = ramp(t, 2.0F, 3.4F) * (1.0F - ramp(t, 9.0F, 10.0F));
                p.body(-4.0F, 0.0F, side * 2.0F * in).head(0.0F, 0.0F, side * 6.0F * in);
                if (x == d.a && (s.passed(2.4F) || s.passed(6.8F))) {
                    heart(x, o);
                }
            });
        }
        d.play("holding", both[0], both[1]);
    }

    /** Something said into the other's ear behind a hand, and the other shakes with laughing at it. */
    private static void whisper(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "whisper", 13.5F);
        for (Script s : both) {
            s.play(7.0F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                float side = rightOf(x, o);
                if (x == d.a) {
                    float in = ramp(t, 0.5F, 1.3F) * (1.0F - ramp(t, 3.6F, 4.4F));
                    x.look(o.figure.face);
                    p.body(-2.0F, side * 8.0F * in, side * 5.0F * in).head(1.5F * wave(t, 1.2F) * in, 0.0F, side * 4.0F * in);
                    if (in > 0.4F) {
                        Moves.toFace(p, side < 0.0F);
                    }
                } else {
                    boolean told = t > 4.0F && t < 6.2F;
                    x.look(told || t < 0.8F || t > 6.2F ? o.figure.face : new Vector3f(0.0F, x.stage.height * 0.5F, 0.0F));
                    p.head(told ? 3.0F : 0.0F, 0.0F, told ? -side * 5.0F : side * 6.0F);
                    if (told) {
                        p.arms(60.0F, -18.0F).shrug(0.9F + 0.6F * wave(t, 1.6F));
                    }
                }
                if (x == d.a && s.passed(5.2F)) {
                    heart(x, o);
                }
            });
        }
        d.play("whisper", both[0], both[1]);
    }

    /** To one tune, from side to side, shoulder to shoulder. */
    private static void sing(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "sing", 13.5F);
        for (Script s : both) {
            s.play(9.0F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                x.look(t > 3.6F && t < 5.4F || t > 8.0F ? o.figure.face : new Vector3f(0.0F, x.stage.height * 0.7F, 0.0F));
                // Both the same way in the picture.
                float side = rightOf(x, o) * (x == d.a ? 1.0F : -1.0F);
                float sway = wave(t, 0.3F) * ramp(t, 0.4F, 1.4F) * (1.0F - ramp(t, 8.0F, 9.0F));
                p.arms(46.0F, -12.0F).body(-3.0F, 0.0F, side * sway * 4.0F).head(0.0F, 0.0F, side * sway * 9.0F);
                if (s.passed(x == d.a ? 1.4F : 2.9F) || s.passed(x == d.a ? 5.0F : 6.6F)) {
                    x.stage.world.puff("note", x.figure.headTop);
                }
            });
        }
        d.play("sing", both[0], both[1]);
    }

    /** One nods off against the other, who keeps quite still and looks down at them now and then. */
    private static void lean(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "lean", 13.5F);
        for (Script s : both) {
            s.play(12.0F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                float side = rightOf(x, o);
                float in = ramp(t, 1.0F, 4.0F) * (1.0F - ramp(t, 10.2F, 11.2F));
                p.arms(44.0F, -12.0F);
                if (x == d.b) {
                    p.headOnly(14.0F * in, 0.0F, side * 11.0F * in).body(-5.0F + 3.0F * in, 0.0F, side * 6.0F * in);
                } else {
                    x.look(t > 3.6F && t < 5.8F || t > 9.4F ? o.figure.face : new Vector3f(0.0F, x.stage.height * 0.6F, 0.0F));
                    p.body(-3.0F, 0.0F, -side);
                }
                if (x == d.a && s.passed(5.0F)) {
                    heart(x, o);
                }
            });
        }
        d.play("lean", both[0], both[1]);
    }

    /** Up there: one shows the other the top of the tree, and they look at it together. */
    private static void wish(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "wish", 13.5F);
        for (Script s : both) {
            s.play(6.6F, (x, p, t) -> {
                Actor o = d.other(x);
                Vector3f top = new Vector3f(0.0F, x.stage.height - 2.0F, 0.0F);
                outward(x);
                x.armSwing = 0.0F;
                x.look(t < 0.9F || t > 5.0F ? o.figure.face : top);
                p.body(-6.0F, 0.0F, 0.0F).head(0.0F, 0.0F, rightOf(x, o) * 5.0F);
                if (x == d.a && t > 0.8F && t < 4.2F) {
                    // With the hand away from the other.
                    Moves.reach(x, p, rightOf(x, o) < 0.0F, top);
                }
            });
        }
        d.play("wish", both[0], both[1]);
    }

    /** One has a cookie; now both have half of one. */
    private static void share(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = besides(d, "share", 13.5F);
        for (Script s : both) {
            s.play(3.0F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                x.look(o.figure.face);
                boolean right = rightOf(x, o) > 0.0F;
                boolean given = t > 1.9F;
                if (x == d.a || given) {
                    prop(x, right);
                }
                if (t < 2.4F) {
                    Moves.reach(x, p, right, new Vector3f((x.x + o.x) * 0.5F, 11.0F, (x.z + o.z) * 0.5F).add(ahead(x, 8.0F)));
                }
                p.head(0.0F, 0.0F, x == d.a ? 6.0F : 0.0F);
            }).play(6.4F, (x, p, t) -> {
                Actor o = d.other(x);
                outward(x);
                x.armSwing = 0.0F;
                boolean right = rightOf(x, o) > 0.0F;
                if (t < 5.4F) {
                    prop(x, right);
                }
                float late = x == d.a ? 0.0F : 0.5F;
                Scenes.bites(x, p, right, t, 1.2F + late, 2.9F + late, 4.5F + late);
                x.look(t > 5.4F ? o.figure.face : new Vector3f(0.0F, x.stage.height * 0.5F, 0.0F));
                if (x == d.a && s.passed(5.6F)) {
                    heart(x, o);
                }
            });
        }
        d.play("share", both[0], both[1]);
    }

    private static void prop(Actor x, boolean right) {
        if (right) {
            x.propR = "cookie";
        } else {
            x.propL = "cookie";
        }
    }

    private static Vector3f ahead(Actor x, float by) {
        float[] at = x.beside(by, 0.0F);
        return new Vector3f(at[0] - x.x, 0.0F, at[1] - x.z);
    }

    /** See, up there? One shows the other the top of the tree. */
    private static void point(Actor a, Actor b) {
        Duet d = new Duet(a, b, AT);
        Script[] both = {gather(d, "point", 13.0F), gather(d, "point", 13.0F)};
        // The one by the tree shows it, so that no arm goes across a face.
        float[] one = d.spot(a, 13.0F);
        float[] two = d.spot(b, 13.0F);
        Actor shows = Math.hypot(one[0], one[1]) < Math.hypot(two[0], two[1]) ? a : b;
        for (Script s : both) {
            s.play(6.0F, (x, p, t) -> {
                Actor o = d.other(x);
                Vector3f top = new Vector3f(0.0F, x.stage.height - 2.0F, 0.0F);
                x.turnTo(t < 4.4F ? new Vector3f(x.stage.eye).mul(0.35F) : new Vector3f(o.x, 0.0F, o.z));
                x.armSwing = 0.0F;
                x.look(t < 0.7F || t > 4.4F ? o.figure.face : top);
                if (x == shows && t > 0.5F && t < 3.8F) {
                    x.reachR(p, top);
                    p.head(0.0F, 0.0F, 6.0F);
                } else if (x != shows && t > 1.4F) {
                    Moves.clasped(p);
                    p.head(0.0F, 0.0F, -8.0F);
                } else {
                    Moves.behindBack(p);
                }
            });
        }
        d.play("point", both[0], both[1]);
    }
}
