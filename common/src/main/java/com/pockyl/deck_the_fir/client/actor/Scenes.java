package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

import java.util.List;
import java.util.function.Consumer;

import static com.pockyl.deck_the_fir.client.actor.Moves.during;
import static com.pockyl.deck_the_fir.client.actor.Moves.ramp;
import static com.pockyl.deck_the_fir.client.actor.Moves.wave;

/**
 * What one figure does with itself while there is nothing to hang: small quiet things, each with a beginning and an end (the
 * fir smelled, a look up at the star, a nod off), each growing out of how it stands or sits at the moment.
 * It stays as it is, standing or sitting, for minutes ({@link Stage#settled}). Nothing here is quick: it is
 * a winter evening by the tree. All of it is played to whoever looks on, half turned to them, but never looks at them.
 */
final class Scenes {
    /** A scene: puts its steps into a script. */
    private record Scene(String name, Consumer<Script> steps) {
    }

    private static final List<Scene> STANDING = List.of(
            new Scene("admire", Scenes::admire), new Scene("sway", Scenes::sway), new Scene("adore", Scenes::adore),
            new Scene("smell", Scenes::smell), new Scene("count", Scenes::count), new Scene("rock", Scenes::rock),
            new Scene("tidy", Scenes::tidy), new Scene("wander", Scenes::wander));
    private static final List<Scene> HOLDING = List.of(
            new Scene("ponder", Scenes::ponder), new Scene("cradle", Scenes::cradle), new Scene("offer", Scenes::offer),
            new Scene("shine", Scenes::shine), new Scene("wander", Scenes::wander));
    private static final List<Scene> SITTING = List.of(
            new Scene("hum", Scenes::hum), new Scene("star", Scenes::star), new Scene("doze", Scenes::doze),
            new Scene("cookie", Scenes::cookie), new Scene("lap", Scenes::lap), new Scene("adore", Scenes::adore),
            new Scene("count", Scenes::count));
    private static final List<Scene> ON_BACK = List.of(
            new Scene("lull", s -> s.pause(5.0F)), new Scene("feet", Scenes::feet), new Scene("pointUp", Scenes::pointUp));

    /** Those it goes somewhere in. */
    private static final List<String> WALKS = List.of("tidy", "wander", "smell");

    private Scenes() {
    }

    /** The next thing {@code a} does by itself. */
    static void next(Actor a) {
        if (a.stage.astray(a)) {
            // Over to where it is seen, and there again as it was.
            boolean sat = a.posture.ground() && !a.carries;
            Script s = new Script("go").into(Posture.STAND);
            float[] spot = a.stage.restSpot(a);
            s.go(x -> spot, Gait.STROLL, (x, p, t) -> x.stage.faceRest(x));
            if (sat) {
                s.pause(0.8F).into(Posture.SIT);
            }
            a.start(s);
            return;
        }
        Actor near = a.stage.other(a);
        if (a.posture == Posture.STAND && near != null && a.distance(near.x, near.z) < 15.0F) {
            // Too close for anything but a scene for two: a few steps aside.
            float far = Math.max(1.0F, a.distance(near.x, near.z));
            float[] spot = {near.x + (a.x - near.x) / far * 21.0F, near.z + (a.z - near.z) / far * 21.0F};
            a.start(new Script("aside").go(x -> spot, Gait.SIDE));
            return;
        }
        if (!a.wowed) {
            a.wowed = true;
            a.start(wow());
            return;
        }
        Posture to = a.stage.settled(a);
        if (to != a.posture) {
            Script s = new Script("settle");
            if (a.posture == Posture.STAND && a.random.nextBoolean()) {
                yawn(s);
            }
            a.start(s.into(to));
            return;
        }
        List<Scene> from = switch (a.posture) {
            case STAND -> a.carries ? HOLDING : STANDING;
            case SIT -> SITTING;
            case BACK -> ON_BACK;
        };
        // It keeps out of the way of one at work.
        boolean busy = near != null && (near.working() || near.sinceWork < 5.0F);
        Scene scene = from.get(a.random.nextInt(from.size()));
        for (int i = 0; i < 12 && (a.lately.contains(scene.name) || busy && WALKS.contains(scene.name)); i++) {
            scene = from.get(a.random.nextInt(from.size()));
        }
        Script s = new Script(scene.name);
        s.run(x -> x.stage.faceRest(x));
        scene.steps.accept(s);
        a.start(s);
    }

    /** A scene by name (the preview), or null. */
    static Script named(String name) {
        switch (name) {
            case "wow":
                return wow();
            case "celebrate":
                return celebrate();
            case "dress":
                return dress(true);
            case "yawn":
                Script yawn = new Script(name);
                yawn(yawn);
                return yawn;
            default:
                break;
        }
        for (List<Scene> list : List.of(STANDING, HOLDING, SITTING, ON_BACK)) {
            for (Scene scene : list) {
                if (scene.name.equals(name)) {
                    Script s = new Script(name);
                    scene.steps.accept(s);
                    return s;
                }
            }
        }
        return null;
    }

    // --- At the sight of the tree ----------------------------------------------------------------------------------------

    /** The first look at the tree, from the bottom to the top, and the hands come together before the chest. */
    private static Script wow() {
        return new Script("wow").play(4.4F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.look(new Vector3f(0.0F, 4.0F + a.stage.height * ramp(t, 0.3F, 2.6F), 0.0F));
            p.body(-6.0F * ramp(t, 1.0F, 2.4F), 0.0F, 0.0F);
            if (t > 1.8F) {
                Moves.clasped(p);
                p.head(0.0F, 0.0F, 7.0F).put(Rig.HEEL, 0.7F);
            }
        }).play(1.8F, (a, p, t) -> {
            a.stage.faceRest(a);
            a.look(a.stage.dear(a));
            Moves.clasped(p);
            p.head(0.0F, 0.0F, -9.0F);
        });
    }

    // --- After an ornament ------------------------------------------------------------------------------------------------

    /** Is it straight? The head on one side, then on the other, and it is. */
    static void tilt(Script s, Vector3f hook) {
        s.play(3.4F, (a, p, t) -> {
            a.turnTo(hook);
            a.look(hook);
            float side = during(t, 0.5F, 1.2F, 0.5F) - during(t, 2.0F, 2.6F, 0.5F);
            Moves.behindBack(p);
            p.hip(side * 0.8F, 0.0F, 0.0F).body(-2.0F, 0.0F, side * 4.0F).head(0.0F, 0.0F, side * 11.0F);
        });
    }

    /** So pretty: hands together, a little up on the toes, and a fond look. */
    static void glad(Script s, Vector3f hook) {
        s.play(3.2F, (a, p, t) -> {
            if (t < 1.6F) {
                a.turnTo(hook);
            } else {
                a.stage.faceRest(a);
            }
            a.look(t < 1.6F ? hook : a.stage.dear(a));
            Moves.clasped(p);
            p.head(-2.0F, 0.0F, 9.0F * ramp(t, 0.2F, 1.0F) - 16.0F * ramp(t, 1.8F, 2.6F)).put(Rig.HEEL, 0.9F * during(t, 0.8F, 1.6F, 0.5F));
        });
    }

    /** Look what I hung: a hand out to it, turned half out, and a look at the other one, or at the tree. */
    static void show(Script s, Vector3f hook) {
        s.play(3.2F, (a, p, t) -> {
            a.turnTo(hook.x * 0.55F + a.stage.eye.x * 0.45F, hook.z * 0.55F + a.stage.eye.z * 0.45F);
            a.look(t < 0.8F || t > 2.5F ? hook : a.stage.dear(a));
            a.armSwing = 0.0F;
            p.armL(-10.0F, 6.0F).head(0.0F, 0.0F, 8.0F * ramp(t, 0.6F, 1.4F));
            if (t < 2.6F) {
                a.reachR(p, hook);
            }
        });
    }

    /** Another hung something: how lovely. */
    static Script cheerFor(Actor by) {
        return new Script("cheer").play(3.0F, (a, p, t) -> {
            a.turnTo(by);
            a.look(by.figure.face);
            a.armSwing = 0.0F;
            Moves.clasped(p);
            if (t > 0.6F && t < 2.4F) {
                // A soft clap.
                p.arms(64.0F, -14.0F + 6.0F * wave(t, 1.5F));
            }
            p.head(3.0F * wave(t, 0.7F), 0.0F, 7.0F);
        });
    }

    /** The whole tree is full: the arms go up to it, sparks, and a happy look round. */
    static Script celebrate() {
        return new Script("celebrate").into(Posture.STAND).play(3.4F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.look(new Vector3f(0.0F, a.stage.height, 0.0F));
            a.armSwing = 0.0F;
            float sway = wave(t, 0.4F);
            p.arms(20.0F, 128.0F + 8.0F * sway).body(-5.0F, 0.0F, 3.0F * sway).put(Rig.HEEL, 1.0F);
            if (a.script.passed(0.8F) || a.script.passed(2.0F)) {
                a.stage.world.puff("spark", a.figure.handR);
                a.stage.world.puff("spark", a.figure.handL);
            }
        }).play(2.6F, (a, p, t) -> {
            a.stage.faceRest(a);
            a.look(a.stage.dear(a));
            Moves.clasped(p);
            p.head(0.0F, 0.0F, 10.0F);
            if (a.script.passed(0.7F)) {
                a.stage.world.puff("heart", a.figure.headTop);
            }
        });
    }

    /** A garland goes on the tree: both arms lift it up, slowly. Off: they bring it down. */
    static Script dress(boolean on) {
        return new Script("dress").play(2.0F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.armSwing = 0.0F;
            float up = on ? ramp(t, 0.3F, 1.5F) : 1.0F - ramp(t, 0.3F, 1.5F);
            a.look(new Vector3f(0.0F, a.stage.height * (0.3F + 0.6F * up), 0.0F));
            p.arms(38.0F + 92.0F * up, 6.0F + 10.0F * up).body(6.0F - 9.0F * up, 0.0F, 0.0F);
            if (a.posture == Posture.STAND) {
                p.put(Rig.HEEL, up);
            }
            if (on && a.script.passed(1.3F)) {
                a.stage.world.puff("spark", a.figure.handR);
                a.stage.world.puff("spark", a.figure.handL);
            }
        }).play(1.6F, (a, p, t) -> {
            a.look(new Vector3f(0.0F, a.stage.height * 0.55F, 0.0F));
            Moves.folded(p);
            p.body(-3.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 9.0F);
        });
    }

    // --- Standing -----------------------------------------------------------------------------------------------------------

    /** Hands behind the back, the eyes slowly up the tree. */
    private static void admire(Script s) {
        s.play(5.0F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.look(new Vector3f(0.0F, a.stage.height * (0.15F + 0.85F * ramp(t, 0.5F, 3.8F)), 0.0F));
            Moves.behindBack(p);
            p.body(-5.0F * ramp(t, 1.0F, 3.5F), 0.0F, 0.0F).head(0.0F, 0.0F, 6.0F * wave(t, 0.14F));
        }).play(1.8F, (a, p, t) -> {
            a.stage.faceRest(a);
            a.look(a.stage.dear(a));
            Moves.behindBack(p);
            p.head(0.0F, 0.0F, 9.0F);
        });
    }

    /** From side to side to a tune of its own. */
    private static void sway(Script s) {
        s.play(6.4F, (a, p, t) -> {
            float side = wave(t, 0.32F) * ramp(t, 0.0F, 0.8F) * (1.0F - ramp(t, 5.6F, 6.4F));
            Moves.folded(p);
            p.hip(side * 1.1F, 0.0F, 0.0F).body(0.0F, 0.0F, side * 4.0F).head(0.0F, 0.0F, side * 8.0F);
            if (a.script.passed(1.2F) || a.script.passed(4.0F)) {
                a.stage.world.puff("note", a.figure.headTop);
            }
        });
    }

    /** Both hands at the cheeks: how lovely it is. */
    private static void adore(Script s) {
        s.play(4.6F, (a, p, t) -> {
            a.armSwing = 0.0F;
            float side = wave(t, 0.22F) * ramp(t, 0.6F, 1.4F);
            a.look(new Vector3f(0.0F, a.stage.height * 0.7F, 0.0F));
            p.arms(88.0F, -20.0F).shrug(1.0F).body(-2.0F, 0.0F, side * 3.0F).head(0.0F, 0.0F, side * 8.0F);
        }).play(1.6F, (a, p, t) -> {
            a.look(a.stage.dear(a));
            Moves.folded(p);
            p.head(0.0F, 0.0F, 8.0F);
        });
    }

    /** Leans in to the branches, breathes the fir in, and out again with the eyes up. */
    private static void smell(Script s) {
        float[][] spot = new float[1][];
        s.run(a -> spot[0] = Stage.round(Stage.angle(a.x, a.z), a.stage.skirt + 8.5F));
        s.go(a -> spot[0], Gait.STROLL, (a, p, t) -> a.turnTo(0.0F, 0.0F));
        s.play(2.6F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.armSwing = 0.0F;
            float in = ramp(t, 0.2F, 1.3F);
            Moves.behindBack(p);
            p.body(17.0F * in, 0.0F, 0.0F).headOnly(8.0F - 12.0F * ramp(t, 1.2F, 2.4F), 0.0F, 4.0F).put(Rig.SQUASH, 1.0F + 0.02F * in).put(Rig.HEEL, 0.6F * in);
        }).play(2.4F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.look(new Vector3f(0.0F, a.stage.height, 0.0F));
            Moves.clasped(p);
            p.body(-5.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 9.0F);
        });
    }

    /** How many are there? A hand from one to the next, with a small nod at each. */
    private static void count(Script s) {
        s.play(4.8F, (a, p, t) -> {
            if (a.posture == Posture.STAND) {
                a.turnTo(0.0F, 0.0F);
            }
            a.armSwing = 0.0F;
            int at = Math.min(4, (int) (t / 0.9F));
            float up = 0.35F + 0.13F * at;
            float[] by = Stage.round(Stage.angle(a.x, a.z) + (at % 2 == 0 ? 24.0F : -24.0F), a.stage.skirt * (1.0F - up));
            Vector3f to = new Vector3f(by[0], a.stage.height * up, by[1]);
            a.look(to);
            if (t < 4.3F) {
                a.reachR(p, to);
            }
            p.head(4.0F * during(t % 0.9F, 0.5F, 0.6F, 0.2F), 0.0F, 5.0F);
        }).play(1.6F, (a, p, t) -> {
            a.look(a.stage.dear(a));
            Moves.clasped(p);
            p.head(0.0F, 0.0F, -8.0F);
        });
    }

    /** Heel to toe, hands behind its back, the eyes on the tree, then on the toes. */
    private static void rock(Script s) {
        s.play(5.4F, (a, p, t) -> {
            a.armSwing = 0.0F;
            float to = wave(t, 0.35F) * ramp(t, 0.0F, 0.8F) * (1.0F - ramp(t, 4.6F, 5.4F));
            float[] toes = a.beside(8.0F, 0.0F);
            a.look(t > 2.6F && t < 4.2F ? new Vector3f(toes[0], 0.0F, toes[1]) : new Vector3f(0.0F, a.stage.height * 0.6F, 0.0F));
            Moves.behindBack(p);
            p.body(to * 2.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 6.0F).put(Rig.HEEL, 0.6F + 0.6F * to);
        });
    }

    /** An ornament hangs a little crooked: over to it, and it is put right. */
    private static void tidy(Script s) {
        Vector3f hook = new Vector3f();
        float[][] spot = new float[1][];
        s.run(a -> {
            hook.set(a.stage.lastHook);
            if (hook.y > 27.0F || hook.y < 14.0F || Math.hypot(hook.x, hook.z) < 4.0F) {
                float[] on = Stage.round(Stage.angle(a.x, a.z), a.stage.skirt - 2.0F);
                hook.set(on[0], 21.0F, on[1]);
            }
            spot[0] = a.stage.standFor(a, hook);
        });
        s.play(1.2F, (a, p, t) -> {
            a.turnTo(hook);
            a.look(hook);
            p.head(0.0F, 0.0F, 11.0F);
        });
        s.go(a -> spot[0], Gait.STROLL, (a, p, t) -> {
            a.turnTo(hook);
            a.look(hook);
        });
        s.play(2.2F, (a, p, t) -> {
            a.turnTo(hook);
            a.look(hook);
            a.armSwing = 0.0F;
            p.body(5.0F, -8.0F, 0.0F);
            if (t < 1.5F) {
                a.reachR(p, hook);
            }
            if (a.script.passed(1.0F)) {
                a.stage.world.nudge(hook);
            }
        });
        s.play(2.0F, (a, p, t) -> {
            a.look(hook);
            Moves.behindBack(p);
            p.head(0.0F, 0.0F, 9.0F);
        });
    }

    /** Arms up for a long stretch, and all the air out of it: before it sits down. */
    private static void yawn(Script s) {
        s.play(2.8F, (a, p, t) -> {
            float up = ramp(t, 0.1F, 1.6F);
            a.armSwing = 0.0F;
            p.arms(160.0F * up, 12.0F).body(-8.0F * up, 0.0F, 0.0F).headOnly(-20.0F * up, 0.0F, 0.0F).put(Rig.HEEL, up);
        }).play(1.8F, (a, p, t) -> p.body(5.0F, 0.0F, 0.0F).headOnly(10.0F, 0.0F, 4.0F).arms(8.0F, 3.0F));
    }

    /** Off to see the tree from another side, hands behind its back. */
    private static void wander(Script s) {
        float[][] to = new float[1][];
        s.run(a -> to[0] = a.stage.wander(a));
        s.go(a -> to[0], Gait.STROLL, (a, p, t) -> {
            a.look(new Vector3f(0.0F, a.stage.height * (0.75F + 0.2F * wave(t, 0.15F)), 0.0F));
            if (!a.carries) {
                Moves.behindBack(p);
            }
        });
        s.play(2.6F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.look(new Vector3f(0.0F, a.stage.height * (0.9F - 0.5F * ramp(t, 0.3F, 2.2F)), 0.0F));
            if (!a.carries) {
                Moves.behindBack(p);
            }
            p.body(-3.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 9.0F - 15.0F * ramp(t, 1.0F, 1.9F));
        });
        s.run(a -> a.stage.faceRest(a));
    }

    // --- Holding the next ornament -----------------------------------------------------------------------------------------

    /** Where should it go: held out against the tree, the head on one side, on the other. */
    private static void ponder(Script s) {
        s.play(3.8F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.armSwing = 0.0F;
            float side = during(t, 0.6F, 1.6F, 0.6F) - during(t, 2.6F, 3.4F, 0.6F);
            a.look(a.figure.handR);
            p.armR(88.0F, 2.0F + 9.0F * side).body(0.0F, 0.0F, 2.0F * side).head(0.0F, 0.0F, 10.0F * side);
        }).play(2.2F, (a, p, t) -> {
            a.turnTo(0.0F, 0.0F);
            a.look(new Vector3f(0.0F, a.stage.height * (0.8F - 0.4F * ramp(t, 0.3F, 1.8F)), 0.0F));
            p.head(0.0F, 0.0F, 6.0F);
        });
    }

    /** Both hands round it, the eyes on it, rocking a little. */
    private static void cradle(Script s) {
        s.play(5.4F, (a, p, t) -> {
            a.armSwing = 0.0F;
            float side = wave(t, 0.28F) * ramp(t, 0.0F, 0.8F);
            p.arms(54.0F, -16.0F).hip(side * 0.9F, 0.0F, 0.0F).body(0.0F, 0.0F, side * 3.0F).head(0.0F, 0.0F, side * 6.0F);
            a.look(t < 3.8F ? a.figure.handR : a.stage.dear(a));
        });
    }

    /** This one? Holds it out to the other, or to the tree. */
    private static void offer(Script s) {
        s.play(4.0F, (a, p, t) -> {
            Vector3f dear = a.stage.dear(a);
            a.turnTo(dear);
            a.look(t < 0.8F ? a.figure.handR : dear);
            a.armSwing = 0.0F;
            p.armR(80.0F, 0.0F).armL(-28.0F, -8.0F).body(3.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 10.0F - 17.0F * ramp(t, 2.0F, 2.8F));
        });
    }

    /** Breathes on it, holds it up to the light. */
    private static void shine(Script s) {
        s.play(2.0F, (a, p, t) -> {
            a.armSwing = 0.0F;
            p.arms(80.0F, -20.0F).headOnly(12.0F, 0.0F, 0.0F).body(3.0F, 0.0F, 0.0F);
        }).play(3.0F, (a, p, t) -> {
            a.armSwing = 0.0F;
            a.look(a.figure.handR);
            p.armR(140.0F, 6.0F).armL(-6.0F, 6.0F).body(-5.0F, 0.0F, 0.0F).head(0.0F, 0.0F, 6.0F * wave(t, 0.25F));
            if (a.script.passed(1.4F)) {
                a.stage.world.puff("spark", a.figure.handR);
            }
        });
    }

    // --- On the ground ----------------------------------------------------------------------------------------------------

    /** Feet wagging to a tune, head from side to side. */
    private static void hum(Script s) {
        s.play(6.6F, (a, p, t) -> {
            float side = wave(t, 0.38F) * ramp(t, 0.0F, 0.8F) * (1.0F - ramp(t, 5.8F, 6.6F));
            p.body(-8.0F, 0.0F, side * 3.0F).head(0.0F, 0.0F, side * 9.0F).legR(86.0F, 10.0F + 6.0F * side).legL(86.0F, 10.0F - 6.0F * side);
            if (a.script.passed(1.2F) || a.script.passed(3.8F)) {
                a.stage.world.puff("note", a.figure.headTop);
            }
        });
    }

    /** Leans back and looks up at the top of the tree. */
    private static void star(Script s) {
        s.play(6.0F, (a, p, t) -> {
            if (!a.besideOther()) {
                a.turnTo(0.0F, 0.0F);
            }
            a.look(new Vector3f(0.0F, a.stage.height, 0.0F));
            p.body(-16.0F, 0.0F, 0.0F).arms(-34.0F, 13.0F).head(0.0F, 0.0F, 7.0F * wave(t, 0.12F));
        });
        s.run(a -> a.stage.faceRest(a));
    }

    /** The head sinks, deeper, and comes up again: not asleep at all. */
    private static void doze(Script s) {
        s.play(5.2F, (a, p, t) -> {
            float deep = ramp(t, 0.4F, 3.6F);
            p.headOnly(26.0F * deep + 2.0F * wave(t, 0.3F), 0.0F, 9.0F * deep).body(-7.0F + 9.0F * deep, 0.0F, 3.0F * deep);
        }).play(1.8F, (a, p, t) -> {
            a.look(a.stage.dear(a));
            p.head(0.0F, 0.0F, -7.0F);
        });
    }

    /** A cookie, in three bites. */
    private static void cookie(Script s) {
        s.play(7.0F, (a, p, t) -> {
            a.propR = t < 6.2F ? "cookie" : null;
            a.armSwing = 0.0F;
            p.body(-3.0F, 0.0F, 0.0F);
            bites(a, p, true, t, 1.3F, 3.1F, 4.9F);
        });
    }

    /** Something eaten: the hand goes up to the mouth at each of {@code times}, and down to the lap between. */
    static void bites(Actor a, Rig p, boolean right, float t, float... times) {
        boolean up = false;
        for (float bite : times) {
            up |= t > bite - 0.8F && t < bite + 0.3F;
            if (a.script.passed(bite)) {
                a.stage.world.puff("crumbs", a.figure.face);
                a.stage.world.sound("bite", a.figure.face);
            }
        }
        if (up) {
            Moves.toFace(p, right);
            p.add(Rig.HEAD_P, 8.0F);
        } else if (right) {
            p.armR(54.0F, -8.0F);
        } else {
            p.armL(54.0F, -8.0F);
        }
    }

    /** Hands in the lap, a look round, a fond one at the other or at the tree. */
    private static void lap(Script s) {
        s.play(5.6F, (a, p, t) -> {
            p.arms(46.0F, -12.0F).body(0.0F, 0.0F, 2.0F * wave(t, 0.22F));
            if (t > 2.0F && t < 4.4F) {
                a.look(a.stage.dear(a));
                p.head(0.0F, 0.0F, 10.0F);
            }
        });
    }

    /** The feet wag, to and fro, to a tune in its head. */
    private static void feet(Script s) {
        s.play(6.0F, (a, p, t) -> {
            float side = wave(t, 0.34F) * ramp(t, 0.0F, 0.8F) * (1.0F - ramp(t, 5.2F, 6.0F));
            p.legR(1.0F, 6.0F + 6.0F * side).legL(1.0F, 6.0F - 6.0F * side).head(0.0F, 0.0F, side * 7.0F);
            if (a.script.passed(1.2F) || a.script.passed(3.8F)) {
                a.stage.world.puff("note", a.figure.headTop);
            }
        });
    }

    /** Up there, see? A hand up to the top of the tree or a star. */
    private static void pointUp(Script s) {
        s.play(3.6F, (a, p, t) -> p.armR(82.0F, 4.0F + 5.0F * wave(t, 0.2F)).head(0.0F, 0.0F, -6.0F)).pause(1.2F);
    }
}
