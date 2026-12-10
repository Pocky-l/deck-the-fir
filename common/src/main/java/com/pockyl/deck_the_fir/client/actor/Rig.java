package com.pockyl.deck_the_fir.client.actor;

/**
 * Everything a figure's pose is made of, as plain numbers: degrees and model pixels. Scenes write the pose they want into one
 * of these; springs ({@link Springs}) carry the drawn pose after it.
 *
 * <p>Signs: pitch leans forward (the head: looks down), yaw turns and roll tilts to the figure's own right. An arm's raise lifts
 * it forward and up (90 straight ahead, 180 overhead), out spreads it from the body (below zero: in before the chest). Arms and legs are straight, as
 * the game's are.
 */
final class Rig {
    static final int HIP_X = 0;
    static final int HIP_Y = 1;
    static final int HIP_Z = 2;
    static final int BODY_P = 3;
    static final int BODY_Y = 4;
    static final int BODY_R = 5;
    static final int HEAD_P = 6;
    static final int HEAD_Y = 7;
    static final int HEAD_R = 8;
    /** Raise, out. */
    static final int ARM_R = 9;
    static final int ARM_L = 11;
    static final int LEG_R = 13;
    static final int LEG_L = 15;
    /** How much each foot stands where its step put it (1) instead of going with the leg's own numbers (0). */
    static final int PLANT_R = 17;
    static final int PLANT_L = 18;
    /** Where each foot wants to stand, from its place under the hip: aside, forward. */
    static final int FOOT_RX = 19;
    static final int FOOT_RZ = 20;
    static final int FOOT_LX = 21;
    static final int FOOT_LZ = 22;
    /** Up on its toes. */
    static final int HEEL = 23;
    static final int SHRUG_R = 24;
    static final int SHRUG_L = 25;
    /** Height of the whole figure, 1 its own: under it squashed, over it stretched. */
    static final int SQUASH = 26;
    /** The whole figure tipped about its hips: 90 on its face, -90 on its back. */
    static final int TIP_P = 27;
    static final int TIP_R = 28;
    /** How much the head follows what the figure looks at. */
    static final int LOOK = 29;
    /** How much each hand goes to its target. */
    static final int REACH_R = 30;
    static final int REACH_L = 31;
    static final int SIZE = 32;

    final float[] v = new float[SIZE];

    Rig() {
        rest();
    }

    /** At ease on both feet. */
    Rig rest() {
        java.util.Arrays.fill(v, 0.0F);
        v[SQUASH] = 1.0F;
        v[LOOK] = 1.0F;
        arms(3.0F, 4.0F);
        plant(1.0F, 1.0F);
        return this;
    }

    Rig set(Rig from) {
        System.arraycopy(from.v, 0, v, 0, SIZE);
        return this;
    }

    Rig hip(float right, float up, float forward) {
        v[HIP_X] = right;
        v[HIP_Y] = up;
        v[HIP_Z] = forward;
        return this;
    }

    Rig body(float pitch, float yaw, float roll) {
        return three(BODY_P, pitch, yaw, roll);
    }

    Rig head(float pitch, float yaw, float roll) {
        return three(HEAD_P, pitch, yaw, roll);
    }

    /** The head held by the pose instead of following what the figure looks at. */
    Rig headOnly(float pitch, float yaw, float roll) {
        v[LOOK] = 0.0F;
        return head(pitch, yaw, roll);
    }

    Rig armR(float raise, float out) {
        return two(ARM_R, raise, out);
    }

    Rig armL(float raise, float out) {
        return two(ARM_L, raise, out);
    }

    Rig arms(float raise, float out) {
        return armR(raise, out).armL(raise, out);
    }

    Rig legR(float raise, float out) {
        return two(LEG_R, raise, out);
    }

    Rig legL(float raise, float out) {
        return two(LEG_L, raise, out);
    }

    Rig legs(float raise, float out) {
        return legR(raise, out).legL(raise, out);
    }

    Rig plant(float right, float left) {
        v[PLANT_R] = right;
        v[PLANT_L] = left;
        return this;
    }

    Rig footR(float out, float forward) {
        v[FOOT_RX] = out;
        v[FOOT_RZ] = forward;
        return this;
    }

    Rig footL(float out, float forward) {
        v[FOOT_LX] = out;
        v[FOOT_LZ] = forward;
        return this;
    }

    Rig feet(float out, float forward) {
        return footR(out, forward).footL(out, forward);
    }

    Rig reach(float right, float left) {
        v[REACH_R] = right;
        v[REACH_L] = left;
        return this;
    }

    Rig shrug(float up) {
        v[SHRUG_R] = up;
        v[SHRUG_L] = up;
        return this;
    }

    Rig add(int channel, float amount) {
        v[channel] += amount;
        return this;
    }

    Rig put(int channel, float value) {
        v[channel] = value;
        return this;
    }

    private Rig three(int at, float a, float b, float c) {
        v[at] = a;
        v[at + 1] = b;
        v[at + 2] = c;
        return this;
    }

    private Rig two(int at, float a, float b) {
        v[at] = a;
        v[at + 1] = b;
        return this;
    }
}
