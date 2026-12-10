package com.pockyl.deck_the_fir.client.actor;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A pose worked out into the six parts of the player's model: where each stands and how it is turned, arms and legs
 * straight as the game's. The hips carry the torso, the torso the arms and the head; the feet stay where they stand and the
 * legs find them, so the hips can sway and lean over planted feet. A reaching arm comes a little out of its shoulder.
 *
 * <p>Parts are in the game's model space (y down, 24 at the soles, the front towards -z). The world here is in pixels of a
 * block round the tree's trunk, y up from its floor; a model pixel is {@link #SCALE} of one.
 */
public final class Figure {
    static final float SCALE = 0.9375F;
    public static final int HEAD = 0;
    public static final int BODY = 1;
    public static final int RIGHT_ARM = 2;
    public static final int LEFT_ARM = 3;
    public static final int RIGHT_LEG = 4;
    public static final int LEFT_LEG = 5;
    /** From an arm's pivot to the middle of its fist. */
    static final float HAND = 9.2F;
    /** How far an arm may come out of its shoulder, or draw into it, after what it reaches for. */
    private static final float LOOSE = 1.7F;
    private static final float LEG = 12.0F;
    private static final float RAD = (float) Math.PI / 180.0F;

    /** Pivot of each part, model space. */
    public final Vector3f[] at = new Vector3f[6];
    /** Turn of each part as the game's parts take it: about x, then y, then z, radians. */
    public final Vector3f[] turn = new Vector3f[6];
    /** How long each part is drawn, of its own length. */
    public final float[] length = new float[6];
    /** The whole figure: where its feet stand (world pixels), which way it faces (degrees), tip and squash. */
    public final Vector3f root = new Vector3f();
    public float yaw;
    public float tipPitch;
    public float tipRoll;
    /** Height (model pixels) of the point the figure tips about. */
    public float tipAt;
    public float tall = 1.0F;
    public float wide = 1.0F;

    /** World places of the parts other figures and things are brought to. */
    public final Vector3f headTop = new Vector3f();
    final Vector3f face = new Vector3f();
    final Vector3f chest = new Vector3f();
    final Vector3f handR = new Vector3f();
    final Vector3f handL = new Vector3f();
    final Vector3f shoulderR = new Vector3f();
    final Vector3f shoulderL = new Vector3f();

    private final Matrix4f world = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private final Matrix3f torso = new Matrix3f();
    private final Matrix3f scratch = new Matrix3f();
    private final Quaternionf own = new Quaternionf();
    private final Quaternionf found = new Quaternionf();

    Figure() {
        for (int i = 0; i < 6; i++) {
            at[i] = new Vector3f();
            turn[i] = new Vector3f();
            length[i] = 1.0F;
        }
    }

    /**
     * Works the pose out.
     *
     * @param lookYaw   where the head looks, degrees to the right of the way the figure faces
     * @param lookPitch degrees down
     * @param footR     where each foot stands, world pixels
     * @param reachR    what each hand reaches for, world pixels
     */
    void solve(Rig rig, float x, float z, float facing, float lookYaw, float lookPitch, Vector3f footR, Vector3f footL,
            Vector3f reachR, Vector3f reachL) {
        float[] v = rig.v;
        root.set(x, 0.0F, z);
        yaw = facing;
        tipPitch = v[Rig.TIP_P] * RAD;
        tipRoll = v[Rig.TIP_R] * RAD;
        tipAt = Math.max(0.0F, 12.0F + v[Rig.HIP_Y]);
        tall = clamp(v[Rig.SQUASH], 0.6F, 1.35F);
        wide = 1.0F / (float) Math.sqrt(tall);
        world.identity().translate(root).rotateY(-yaw * RAD)
                .scale(SCALE * wide, SCALE * tall, SCALE * wide)
                .translate(0.0F, tipAt, 0.0F).rotateX(tipPitch).rotateZ(tipRoll).translate(0.0F, -tipAt, 0.0F);
        world.invert(inverse);

        Vector3f right = toModel(footR, new Vector3f());
        Vector3f left = toModel(footL, new Vector3f());
        Vector3f hip = new Vector3f(-v[Rig.HIP_X], 12.0F - v[Rig.HIP_Y] - v[Rig.HEEL] / SCALE, -v[Rig.HIP_Z]);
        Matrix3f pelvis = new Matrix3f().rotateY(v[Rig.BODY_Y] * 0.5F * RAD);
        Vector3f sideR = pelvis.transform(new Vector3f(-1.95F, 0.0F, 0.0F));
        Vector3f sideL = pelvis.transform(new Vector3f(1.95F, 0.0F, 0.0F));
        // The hips come down as far as the standing feet need.
        float most = LEG + Math.max(0.0F, v[Rig.HEEL]) * 0.65F;
        hip.y += Math.max(sink(hip, sideR, right, most) * v[Rig.PLANT_R], sink(hip, sideL, left, most) * v[Rig.PLANT_L]);

        leg(rig, true, new Vector3f(hip).add(sideR), right);
        leg(rig, false, new Vector3f(hip).add(sideL), left);

        torso.identity().rotateY(v[Rig.BODY_Y] * RAD).rotateX(v[Rig.BODY_P] * RAD).rotateZ(-v[Rig.BODY_R] * RAD);
        Vector3f neck = torso.transform(new Vector3f(0.0F, -12.0F, 0.0F)).add(hip);
        place(BODY, neck, torso);
        toWorld(new Vector3f(neck).lerp(hip, 0.35F), chest);

        Matrix3f head = new Matrix3f()
                .rotateY((clamp(lookYaw, -78.0F, 78.0F) * v[Rig.LOOK] + v[Rig.HEAD_Y] + v[Rig.BODY_Y] * 0.3F * (1.0F - v[Rig.LOOK])) * RAD)
                .rotateX(clamp(clamp(lookPitch, -58.0F, 48.0F) * v[Rig.LOOK] + v[Rig.HEAD_P] + v[Rig.BODY_P] * 0.3F, -85.0F, 60.0F) * RAD)
                .rotateZ(-(v[Rig.HEAD_R] + v[Rig.BODY_R] * 0.4F) * RAD);
        place(HEAD, neck, head);
        toWorld(head.transform(new Vector3f(0.0F, -8.0F, 0.0F)).add(neck), headTop);
        toWorld(head.transform(new Vector3f(0.0F, -3.5F, -4.5F)).add(neck), face);

        arm(rig, true, neck, reachR, handR, shoulderR);
        arm(rig, false, neck, reachL, handL, shoulderL);
    }

    private static float sink(Vector3f hip, Vector3f side, Vector3f foot, float most) {
        float dx = hip.x + side.x - foot.x;
        float dz = hip.z + side.z - foot.z;
        float tall = (float) Math.sqrt(Math.max(1.0F, most * most - dx * dx - dz * dz));
        return Math.max(0.0F, foot.y - tall - hip.y);
    }

    private void leg(Rig rig, boolean isRight, Vector3f joint, Vector3f foot) {
        float[] v = rig.v;
        int c = isRight ? Rig.LEG_R : Rig.LEG_L;
        int part = isRight ? RIGHT_LEG : LEFT_LEG;
        float s = isRight ? 1.0F : -1.0F;
        // Low hips on straight legs: the feet slide out before it, so that nothing goes into the ground.
        float high = 24.0F - joint.y;
        float upright = clamp(1.0F - Math.abs(v[Rig.TIP_P]) / 60.0F, 0.0F, 1.0F);
        float least = (float) Math.toDegrees(Math.acos(clamp((high - 1.9F) / 10.1F, 0.0F, 1.0F))) - 7.0F;
        float raise = v[c] + Math.max(0.0F, least - v[c]) * upright;
        own.identity().rotateX(-raise * RAD).rotateZ(s * v[c + 1] * RAD);
        float planted = clamp(v[isRight ? Rig.PLANT_R : Rig.PLANT_L], 0.0F, 1.0F) * clamp((high - 8.5F) / 2.0F, 0.0F, 1.0F);
        length[part] = 1.0F;
        if (planted > 0.001F) {
            Vector3f u = new Vector3f(foot).sub(joint);
            length[part] = 1.0F + (clamp(u.length() / LEG, 0.86F, 1.1F) - 1.0F) * planted;
            own.slerp(towards(own, u.normalize()), planted);
        }
        place(part, joint, scratch.set(own));
    }

    /** {@code from} turned the shortest way so that what hangs down in it points along {@code u}. */
    private Quaternionf towards(Quaternionf from, Vector3f u) {
        Vector3f down = from.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        return found.rotationTo(down, u).mul(from);
    }

    private void arm(Rig rig, boolean isRight, Vector3f neck, Vector3f target, Vector3f hand, Vector3f shoulder) {
        float[] v = rig.v;
        int c = isRight ? Rig.ARM_R : Rig.ARM_L;
        int part = isRight ? RIGHT_ARM : LEFT_ARM;
        float s = isRight ? 1.0F : -1.0F;
        Vector3f joint = torso.transform(new Vector3f(-5.0F * s, 2.0F - v[isRight ? Rig.SHRUG_R : Rig.SHRUG_L], 0.0F)).add(neck);
        own.setFromNormalized(torso).rotateX(-v[c] * RAD).rotateZ(s * v[c + 1] * RAD);
        float reach = clamp(v[isRight ? Rig.REACH_R : Rig.REACH_L], 0.0F, 1.0F);
        if (reach > 0.001F) {
            Vector3f u = toModel(target, new Vector3f()).sub(joint);
            float over = clamp(u.length() - HAND, -LOOSE, LOOSE);
            u.normalize();
            own.slerp(towards(own, u), reach);
            joint.fma(over * reach, u);
        }
        // An arm that goes in across the body stands a little off it, before it or behind, so as not to cut into it.
        Vector3f way = own.transform(new Vector3f(0.0F, 1.0F, 0.0F)).mulTranspose(torso);
        float in = clamp(way.x * s * 5.0F, 0.0F, 2.2F);
        if (in > 0.0F) {
            joint.add(torso.transform(new Vector3f(-s * in * 0.3F, 0.0F, way.z < 0.1F ? -in : in)));
        }
        scratch.set(own);
        place(part, joint, scratch);
        toWorld(joint, shoulder);
        toWorld(scratch.transform(new Vector3f(0.0F, HAND, 0.0F)).add(joint), hand);
    }

    private void place(int part, Vector3f pivot, Matrix3f m) {
        at[part].set(pivot);
        turn[part].set((float) Math.atan2(m.m12, m.m22), (float) Math.asin(clamp(-m.m02, -1.0F, 1.0F)),
                (float) Math.atan2(m.m01, m.m00));
    }

    Vector3f toWorld(Vector3f model, Vector3f out) {
        return world.transformPosition(out.set(model.x, 24.0F - model.y, -model.z));
    }

    Vector3f toModel(Vector3f place, Vector3f out) {
        inverse.transformPosition(out.set(place));
        return out.set(out.x, 24.0F - out.y, -out.z);
    }

    /** The figure's own space (left, up, forward) into the world: how the preview draws it. */
    Matrix4f matrix() {
        return world;
    }

    static float clamp(float value, float low, float high) {
        return value < low ? low : Math.min(value, high);
    }
}
