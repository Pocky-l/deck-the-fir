package com.pockyl.deck_the_fir.client.actor;

import org.joml.Vector3f;

/**
 * The two feet of a figure, each standing where its last step put it until it takes the next: a step is made when the body
 * has moved or turned away from over it. So feet never slide, whatever the body does, and the steps come by themselves:
 * strides on a way, a shuffle on a turn, a shift of one foot for a wider stance.
 */
final class Feet {
    /** How far (pixels) a foot may be from its place before it steps there, standing. */
    private static final float SLACK = 1.5F;

    final Foot right = new Foot(1.0F);
    final Foot left = new Foot(-1.0F);
    private boolean rightNext = true;

    static final class Foot {
        final float side;
        /** Where the sole is, world pixels. */
        final Vector3f at = new Vector3f();
        private final Vector3f from = new Vector3f();
        /** Share of the step made; 1: it stands. */
        float share = 1.0F;

        Foot(float side) {
            this.side = side;
        }

        boolean stands() {
            return share >= 1.0F;
        }
    }

    void snap(float x, float z, float yaw) {
        place(right, x, z, yaw, 0.0F, 0.0F, right.at);
        place(left, x, z, yaw, 0.0F, 0.0F, left.at);
        right.share = left.share = 1.0F;
    }

    /**
     * @param vx      how fast the body moves, pixels a second
     * @param seconds how long a step takes
     * @param height  how high a foot is lifted in it
     */
    void update(Rig rig, float x, float z, float yaw, float vx, float vz, float seconds, float height, float dt) {
        float speed = (float) Math.sqrt(vx * vx + vz * vz);
        Vector3f homeR = place(right, x, z, yaw, rig.v[Rig.FOOT_RX], rig.v[Rig.FOOT_RZ], new Vector3f());
        Vector3f homeL = place(left, x, z, yaw, rig.v[Rig.FOOT_LX], rig.v[Rig.FOOT_LZ], new Vector3f());
        if (rig.v[Rig.PLANT_R] < 0.3F) {
            carry(right, homeR, dt);
        }
        if (rig.v[Rig.PLANT_L] < 0.3F) {
            carry(left, homeL, dt);
        }
        move(right, homeR, vx, vz, seconds, height, dt);
        move(left, homeL, vx, vz, seconds, height, dt);
        if (right.stands() && left.stands()) {
            float offR = flat(right.at, homeR);
            float offL = flat(left.at, homeL);
            float slack = speed > 3.0F ? 0.8F : SLACK;
            if (Math.max(offR, offL) > slack) {
                // On the way the feet take turns; standing, the one further off goes first.
                Foot next = speed > 3.0F ? (rightNext ? right : left) : offR > offL ? right : left;
                next.share = 0.0F;
                next.from.set(next.at);
                rightNext = next == left;
            }
        }
        float heel = Math.max(0.0F, rig.v[Rig.HEEL]) * 0.35F;
        right.at.y = heel + lift(right, height);
        left.at.y = heel + lift(left, height);
    }

    private static float lift(Foot foot, float height) {
        return foot.stands() ? 0.0F : height * (float) Math.sin(Math.PI * Math.min(1.0F, foot.share));
    }

    private static void carry(Foot foot, Vector3f home, float dt) {
        float share = 1.0F - (float) Math.exp(-14.0F * dt);
        foot.at.x += (home.x - foot.at.x) * share;
        foot.at.z += (home.z - foot.at.z) * share;
        foot.share = 1.0F;
    }

    private static void move(Foot foot, Vector3f home, float vx, float vz, float seconds, float height, float dt) {
        if (foot.stands()) {
            return;
        }
        foot.share = Math.min(1.0F, foot.share + dt / seconds);
        // It comes down ahead, so that the body passes over it half way through the next step.
        float ahead = seconds * 0.5F + seconds * (1.0F - foot.share);
        float tx = home.x + vx * ahead;
        float tz = home.z + vz * ahead;
        float s = foot.share * foot.share * (3.0F - 2.0F * foot.share);
        foot.at.x = foot.from.x + (tx - foot.from.x) * s;
        foot.at.z = foot.from.z + (tz - foot.from.z) * s;
    }

    private static Vector3f place(Foot foot, float x, float z, float yaw, float out, float forward, Vector3f dest) {
        float rad = yaw * (float) Math.PI / 180.0F;
        float rx = -(float) Math.cos(rad);
        float rz = -(float) Math.sin(rad);
        float aside = foot.side * (2.0F + out) * Figure.SCALE;
        float ahead = forward * Figure.SCALE;
        return dest.set(x + rx * aside - (float) Math.sin(rad) * ahead, dest.y, z + rz * aside + (float) Math.cos(rad) * ahead);
    }

    private static float flat(Vector3f a, Vector3f b) {
        float dx = a.x - b.x;
        float dz = a.z - b.z;
        return (float) Math.sqrt(dx * dx + dz * dz);
    }
}
