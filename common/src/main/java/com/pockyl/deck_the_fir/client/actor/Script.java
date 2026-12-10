package com.pockyl.deck_the_fir.client.actor;

import java.util.ArrayList;
import java.util.List;

/**
 * Something a figure does from beginning to end, as a row of steps: go there, reach, look back, sit down. A step writes
 * the pose it wants every frame and says when it is over; the springs make one motion of them.
 */
final class Script {
    /** One step: {@code p} holds the posture's own pose to change, {@code t} is the time since the step began. */
    interface Step {
        boolean play(Actor a, Rig p, float t);
    }

    /** A pose over time. */
    interface Pose {
        void play(Actor a, Rig p, float t);
    }

    final String name;
    private final List<Step> steps = new ArrayList<>();
    private int at;
    private float t;
    private float before = -1.0F;
    private boolean begun;
    /** The scene it plays with another figure, or null. */
    Duet duet;
    /** What it does for the tree: no waiting scene, nothing that a click ends. */
    boolean work;

    Script(String name) {
        this.name = name;
    }

    Script then(Step step) {
        steps.add(step);
        return this;
    }

    /** {@code pose} for {@code seconds}. */
    Script play(float seconds, Pose pose) {
        return then((a, p, time) -> {
            pose.play(a, p, time);
            return time >= seconds;
        });
    }

    Script pause(float seconds) {
        return then((a, p, time) -> time >= seconds);
    }

    Script run(java.util.function.Consumer<Actor> what) {
        return then((a, p, time) -> {
            what.accept(a);
            return true;
        });
    }

    /** Walks to where {@code where} says (x, z), in {@code gait}, with {@code pose} over the walk. */
    Script go(java.util.function.Function<Actor, float[]> where, Gait gait, Pose pose) {
        return then((a, p, time) -> {
            float[] to = where.apply(a);
            a.goTo(to[0], to[1], gait);
            pose.play(a, p, time);
            return a.arrived() && time > 0.1F || time > 14.0F;
        });
    }

    Script go(java.util.function.Function<Actor, float[]> where, Gait gait) {
        return go(where, gait, (a, p, time) -> { });
    }

    /** Gets into {@code posture} from whatever it is in. */
    Script into(Posture posture) {
        return then(new Moves.Into(posture));
    }

    /** True once it is over. */
    boolean advance(Actor a, Rig p, float dt) {
        before = begun ? t : -1.0F;
        t = begun ? t + dt : 0.0F;
        begun = true;
        for (int guard = 0; guard < 16; guard++) {
            if (at >= steps.size()) {
                return true;
            }
            if (!steps.get(at).play(a, p, t)) {
                return false;
            }
            at++;
            t = 0.0F;
            before = -1.0F;
            a.posture.pose(p);
        }
        return false;
    }

    /** Whether this frame's step went past {@code time}: for what happens once in it. */
    boolean passed(float time) {
        return before < time && t >= time;
    }
}
