package com.pockyl.deck_the_fir.tree;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Grows a fir from a seed: no two trees alike, the same seed always the same tree, on the client and the server. Model space
 * as {@link FirModel} says; the texture is the 64x64 {@code fir_tree.png}: needle sprays 9 rows tall with the shoot on the
 * middle row and the tip at the right (inner {@code [0,0,16,9]} and {@code [17,0,33,9]}, tips {@code [34,0,46,9]} and
 * {@code [34,10,46,19]}, each with a snowy copy {@link FirModel#SNOW_ROWS} rows down; the dark body {@code [0,10,12,19]}),
 * the leader {@code [13,10,20,19]}, bark {@code [48,0,60,43]}.
 *
 * <p>The crown is a cone with its own fullness and lean: tiers ("whorls") of limbs, fewer, shorter and lifted towards the top,
 * each limb three bones ({@code b<t>_<i>} its yaw round the trunk, {@code _in} its pitch, {@code _tip} its droop) with crossed
 * needle cards, the longer limbs with one or two side twigs on their inner bone ({@code _s<k>}). Hooks: every limb's tip
 * ({@code <t>_<i>}), every twig's tip ({@code <t>_<i>_<k>}) and the top. Short sprigs without hooks fill in between the tiers.
 *
 * <p>The numbers are its size's ({@link FirSize.Habit}); the seed's own part (fuller or leaner, airier, its limbs held up or
 * hanging) is the same at every size, so a tree that grows or is cut back keeps its character.
 */
final class FirGen {
    private static final float TEX = 64.0F;
    /** Most tiers a tree may have, and limbs to a tier of one up to three blocks tall. */
    private static final int MAX_TIERS = 10;
    private static final int MAX_TIERS_TALL = 16;
    private static final int MAX_LIMBS = 10;
    private static final float CROSS = 32.0F;
    /** Where each needle spray starts on the texture: inner {@code u}, tip {@code v}; the body's own island. */
    private static final float[] INNER_U = {0.0F, 17.0F};
    private static final float INNER_LONG = 16.0F;
    private static final float TIP_U0 = 34.0F;
    private static final float TIP_U1 = 46.0F;
    private static final float TIP_LONG = TIP_U1 - TIP_U0;
    private static final float[] TIP_V = {0.0F, 10.0F};
    private static final float BODY_U1 = 12.0F;
    private static final float BODY_V = 10.0F;
    /** Rows in a spray island; a card of an odd width takes the middle rows, so the shoot stays on its axis. */
    private static final int ROWS = 9;

    private final FirSize size;
    private final FirSize.Habit habit;
    private final Random random;
    private final List<FirModel.Bone> bones = new ArrayList<>();
    private final List<FirModel.Hook> hooks = new ArrayList<>();
    private final List<FirModel.Limb> limbs = new ArrayList<>();

    private FirGen(long seed, FirSize size) {
        this.size = size;
        this.habit = size.habit;
        this.random = new Random(seed * 0x5DEECE66DL + 0x1225L);
    }

    static FirModel grow(long seed, FirSize size) {
        FirGen gen = new FirGen(seed, size);
        gen.build();
        return new FirModel(seed, size, gen.bones, gen.indexed(), gen.limbs);
    }

    private void build() {
        // The tree's own build: height, spread, how full the cone is, and a slight lean of the crown to one side.
        float height = habit.height() + random.nextFloat() * habit.heightMore();
        float spread = habit.spread() + random.nextFloat() * habit.spreadMore();
        float fullness = 0.72F + random.nextFloat() * 0.58F;
        // Airy or dense, its limbs held up or hanging, more or fewer to a tier: each tree its own character.
        float airy = 0.92F + random.nextFloat() * 0.28F;
        float hang = (random.nextFloat() * 2.0F - 1.0F) * 4.0F;
        int crowd = random.nextInt(3) - 1;
        float leanAt = random.nextFloat() * 360.0F;
        float lean = random.nextFloat() * 0.1F;
        float twist = random.nextFloat() * 360.0F;

        // The stand is the base block's own model (block/fir_tree_stand*); the trunk rises out of its soil.
        FirModel.Bone trunk = bone("trunk", null, 0, 0, 0, 0, 0, 0);
        float waist = height - habit.waistUnder();
        float thick = habit.trunk();
        float thin = habit.waist();
        bark(trunk, thick, 1, waist);
        bark(trunk, thin, waist, height - Math.min(4.0F, habit.leader() * 0.5F));

        // Tiers from the first one over the stand to a few pixels under the leader, closer together on the way up.
        float start = habit.start();
        float y = start + random.nextFloat() * habit.startMore();
        float crownTop = height - habit.crownUnder();
        int most = size.blocks > 3 ? MAX_TIERS_TALL : MAX_TIERS;
        List<Float> tiers = new ArrayList<>();
        while (y <= crownTop && tiers.size() < most) {
            tiers.add(y);
            float share = (y - start) / (crownTop - start);
            y += (habit.gap() - habit.gapLess() * share) * airy + (random.nextFloat() * 2.0F - 1.0F) * 0.4F;
        }
        float lowest = tiers.get(0);
        float highest = tiers.get(tiers.size() - 1);
        for (int t = 0; t < tiers.size(); t++) {
            float at = tiers.get(t);
            float share = tiers.size() == 1 ? 0.0F : (at - lowest) / (highest - lowest);
            tier(trunk, t, at, share, spread, fullness, leanAt, lean, twist, hang, crowd);
            body(trunk, t, at, share, spread, fullness, twist);
            if (t + 1 < tiers.size()) {
                fill(trunk, t, (at + tiers.get(t + 1)) * 0.5F, share, spread, fullness);
            }
        }

        float leader = habit.leader();
        // A short leader takes the middle columns of the picture and its tip.
        float narrow = leader < 9.0F ? 1.0F : 0.0F;
        FirModel.Bone top = bone("top", trunk, 0, height - leader, 0, 0, random.nextFloat() * 90.0F, (random.nextFloat() * 2.0F - 1.0F) * 3.0F);
        for (float angle : new float[] {0.0F, 90.0F}) {
            Matrix4f turn = new Matrix4f().translation(0, 0, 0).rotateY((float) Math.toRadians(angle));
            float[] picture = {13 + narrow, 10, 20 - narrow, 10 + leader};
            box(top, -3.5F + narrow, height - leader, 0, 3.5F - narrow, height, 0, new float[][] {
                    null, picture, picture, null, null, null}, turn);
        }
        hooks.add(new FirModel.Hook("top", -1, top, top, new Vector3f(0, height - 0.5F, 0), -1, 0.0F));
    }

    /** One whorl of limbs at {@code y}; {@code share} 0 at the lowest tier, 1 at the highest. */
    private void tier(FirModel.Bone trunk, int t, float y, float share, float spread, float fullness, float leanAt, float lean,
            float twist, float hang, int crowd) {
        int count = Math.max(4, Math.min(size.blocks > 3 ? MAX_LIMBS + 2 : MAX_LIMBS,
                Math.round(habit.limbs() - habit.limbsLess() * share) + crowd + random.nextInt(3) - 1));
        float offset = twist + t * 137.5F;
        float reach = spread * (float) Math.pow(1.0F - share * 0.82F, fullness) + habit.beyond();
        for (int i = 0; i < count; i++) {
            float yaw = offset + i * 360.0F / count + jitter(9.0F);
            float leaning = 1.0F + lean * (float) Math.cos(Math.toRadians(yaw - leanAt));
            float length = reach * leaning * (0.84F + random.nextFloat() * 0.24F);
            if (random.nextFloat() < 0.07F) {
                length *= 0.68F;
            }
            length = Math.max(habit.shortest(), length);
            limb(trunk, t, i, y, yaw, length, share, hang);
        }
    }

    private void limb(FirModel.Bone trunk, int t, int i, float y, float yaw, float length, float share, float hang) {
        String name = "b" + t + "_" + i;
        float inner = Math.max(length * 0.55F, length - TIP_LONG);
        float outer = length - inner;
        float pitch = lerp(-13.0F, 6.0F, share) - hang * (1.0F - share) + jitter(3.0F);
        float droop = lerp(-15.0F, -3.0F, share) + jitter(3.0F);
        // A long low limb hanging down would put its ornament on the floor: it is held up so its end stays over 12 pixels.
        double end0 = y - inner * Math.sin(Math.toRadians(-pitch)) - outer * Math.sin(Math.toRadians(-(pitch + droop)));
        if (end0 < habit.lowestEnd()) {
            pitch += (float) Math.toDegrees((habit.lowestEnd() - end0) / length);
        }
        int width = Math.max(5, habit.shoots() - (share < habit.narrowAt() ? 0 : share < habit.narrowerAt() ? 2 : 4));
        float innerU = INNER_U[random.nextInt(2)];
        float tipV = TIP_V[random.nextInt(2)];

        FirModel.Bone turn = bone(name, trunk, 0, y, 0, 0, yaw, 0);
        FirModel.Bone in = bone(name + "_in", turn, 0, y, 0, 0, 0, pitch);
        // A limb longer than its picture starts with a piece more of it, out of the dark of the crown.
        float more = Math.max(0.0F, inner - INNER_LONG);
        if (more > 0.0F) {
            cards(in, 0.5F, y, more, width, innerU, innerU + INNER_LONG, 0.0F);
        }
        cards(in, 0.5F + more, y, inner - more, width, innerU, innerU + INNER_LONG, 0.0F);
        float end = 0.5F + inner;
        FirModel.Bone tip = bone(name + "_tip", in, end, y, 0, 0, jitter(6.0F), droop);
        cards(tip, end, y, outer, width, TIP_U0, TIP_U1, tipV);
        hooks.add(new FirModel.Hook(t + "_" + i, -1, tip, in, new Vector3f(end + outer - 0.5F, y - 0.5F, 0), t, 1.0F));
        limbs.add(new FirModel.Limb(t, yaw, new FirModel.Bone[] {in, in, tip},
                new Vector3f[] {new Vector3f(2.0F, y, 0), new Vector3f(end, y, 0), new Vector3f(end + outer, y, 0)}, length));

        // Side twigs on the inner bone of the longer limbs, off alternate sides, pointing on and down.
        int twigs = length >= habit.manyFrom() ? 3 : length >= habit.twigsFrom() ? 2 : length >= habit.twigFrom() ? 1 : 0;
        float side = random.nextBoolean() ? 1.0F : -1.0F;
        for (int k = 0; k < twigs; k++) {
            float along = 0.5F + inner * (twigs == 1 ? 0.75F : twigs == 3 ? 0.5F + 0.22F * k : k == 0 ? 0.55F : 0.9F) + jitter(0.4F);
            float twig = Math.max(3.0F, length * (0.32F + random.nextFloat() * 0.1F));
            float spreadAngle = side * (42.0F + random.nextFloat() * 18.0F);
            FirModel.Bone sprig = bone(name + "_s" + k, in, along, y, 0, 0, spreadAngle, -8.0F - random.nextFloat() * 10.0F);
            cards(sprig, along, y, twig, Math.min(7, habit.shoots()), TIP_U0, TIP_U1, TIP_V[random.nextInt(2)]);
            // A hook for the top is always left.
            if (hooks.size() < size.maxHooks - 1) {
                hooks.add(new FirModel.Hook(t + "_" + i + "_" + k, -1, sprig, in,
                        new Vector3f(along + twig - 0.5F, y - 0.5F, 0), t, (along / length) * 0.8F));
            }
            side = -side;
        }
    }

    /**
     * The dark body of the crown: short sprigs round the trunk at about half the tier's reach, steeply down, in the deeper
     * needle shade. No hooks; they close the gaps between tiers so the tree reads as a full cone, not a stack of discs.
     */
    private void body(FirModel.Bone trunk, int t, float y, float share, float spread, float fullness, float twist) {
        int count = Math.max(5, Math.round(Math.min(9.0F, habit.limbs()) - 4.0F * share));
        float reach = spread * (float) Math.pow(1.0F - share * 0.82F, fullness) + habit.beyond();
        float length = Math.max(3.0F, Math.min(BODY_U1, reach * 0.62F));
        for (int i = 0; i < count; i++) {
            float yaw = twist + t * 137.5F + (i + 0.5F) * 360.0F / count + jitter(12.0F);
            FirModel.Bone turn = bone("k" + t + "_" + i, trunk, 0, y, 0, 0, yaw, 0);
            FirModel.Bone sprig = bone("k" + t + "_" + i + "_in", turn, 0, y, 0, 0, 0, -30.0F + jitter(5.0F));
            cards(sprig, 0.5F, y, length + jitter(0.8F), (int) habit.body(), 0.0F, BODY_U1, BODY_V);
        }
    }

    /** Short sprigs between two tiers, without hooks, so the trunk does not show through at eye level. */
    private void fill(FirModel.Bone trunk, int t, float y, float share, float spread, float fullness) {
        int count = Math.max(4, Math.round(6.0F - 2.0F * share));
        float length = Math.max(3.0F, (spread * (float) Math.pow(1.0F - share * 0.82F, fullness)) * 0.42F);
        for (int i = 0; i < count; i++) {
            FirModel.Bone turn = bone("f" + t + "_" + i, trunk, 0, y, 0, 0, (i + 0.5F) * 360.0F / count + jitter(15.0F) + t * 61.0F, 0);
            FirModel.Bone sprig = bone("f" + t + "_" + i + "_in", turn, 0, y, 0, 0, 0, -26.0F + jitter(4.0F));
            cards(sprig, 0.5F, y, length + jitter(0.6F), Math.min(7, habit.shoots()), TIP_U0, TIP_U1, TIP_V[random.nextInt(2)]);
        }
    }

    // --- Parts --------------------------------------------------------------------------------------------------------

    private FirModel.Bone bone(String name, FirModel.Bone parent, float x, float y, float z, float rx, float ry, float rz) {
        FirModel.Bone bone = new FirModel.Bone(bones.size(), name, parent, new Vector3f(x, y, z), new Vector3f(rx, ry, rz));
        bones.add(bone);
        return bone;
    }

    /**
     * A needle card along +x from {@code x0}, {@code length} long and {@code width} (odd) wide, crossed with its twin round
     * the branch's axis. Its picture is the island from {@code u0} to {@code u1} on rows {@code v}..{@code v + 9}, the middle
     * {@code width} rows: the tip of the picture at the card's tip, cropped at the root for a short card. The picture's upper
     * rows (the lit top of the spray, where snow lies) go on the upper half of both cards, seen from above or below.
     */
    private void cards(FirModel.Bone bone, float x0, float y, float length, int width, float u0, float u1, float v) {
        float from = Math.max(u0, u1 - length);
        float top = v + (ROWS - width) / 2;
        float[] upper = {from, top, u1, top + width};
        float[] lower = {from, top + width, u1, top};
        float half = width / 2.0F;
        for (float angle : new float[] {CROSS, -CROSS}) {
            Matrix4f turn = new Matrix4f().translation(x0, y, 0).rotateX((float) Math.toRadians(angle)).translate(-x0, -y, 0);
            // Turned up by a positive angle, a card's north edge rises: its up face takes the picture as it is.
            boolean north = angle > 0.0F;
            box(bone, x0, y, -half, x0 + length, y, half, new float[][] {north ? upper : lower, null, null, null, null, north ? lower : upper},
                    turn);
        }
    }

    /** A piece of trunk {@code half} pixels thick to each side, from {@code from} up to {@code to}. */
    private static void bark(FirModel.Bone trunk, float half, float from, float to) {
        box(trunk, -half, from, -half, half, to, half, bark(half * 2.0F, to - from), null);
    }

    /** The bark of a trunk piece {@code side} pixels across and {@code tall} high, the strip stretched over its height. */
    private static float[][] bark(float side, float tall) {
        float v = Math.min(41.0F, tall);
        side = Math.min(3.0F, side);
        return new float[][] {null, {48, 0, 48 + side, v}, {54, 0, 54 + side, v}, {51, 0, 51 + side, v}, {57, 0, 57 + side, v}, null};
    }

    /**
     * A box's faces, in Blockbench's way of laying a picture on each: {@code faces} up, north, south, east, west, down, each
     * {@code [u0, v0, u1, v1]} in texture pixels or null for none. {@code turn} turns the box in place (null for none).
     */
    private static void box(FirModel.Bone bone, float x0, float y0, float z0, float x1, float y1, float z1, float[][] faces, Matrix4f turn) {
        String[] sides = {"up", "north", "south", "east", "west", "down"};
        for (int f = 0; f < sides.length; f++) {
            float[] uv = faces[f];
            if (uv == null) {
                continue;
            }
            float[] c = corners(sides[f], x0, y0, z0, x1, y1, z1);
            Vector3f normal = switch (sides[f]) {
                case "north" -> new Vector3f(0, 0, -1);
                case "south" -> new Vector3f(0, 0, 1);
                case "east" -> new Vector3f(1, 0, 0);
                case "west" -> new Vector3f(-1, 0, 0);
                case "up" -> new Vector3f(0, 1, 0);
                default -> new Vector3f(0, -1, 0);
            };
            if (turn != null) {
                turn.transformDirection(normal).normalize();
                Vector3f p = new Vector3f();
                for (int i = 0; i < 4; i++) {
                    turn.transformPosition(p.set(c[i * 3], c[i * 3 + 1], c[i * 3 + 2]));
                    c[i * 3] = p.x;
                    c[i * 3 + 1] = p.y;
                    c[i * 3 + 2] = p.z;
                }
            }
            float u0 = uv[0] / TEX;
            float v0 = uv[1] / TEX;
            float u1 = uv[2] / TEX;
            float v1 = uv[3] / TEX;
            // Corners go top-left, bottom-left, bottom-right, top-right of the face's picture.
            bone.quads.add(new FirModel.Quad(c, new float[] {u0, v0, u0, v1, u1, v1, u1, v0}, normal));
        }
    }

    /** The face's corners as its picture is laid on it, counter-clockwise seen from outside. */
    private static float[] corners(String side, float x0, float y0, float z0, float x1, float y1, float z1) {
        return switch (side) {
            case "north" -> new float[] {x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0};
            case "south" -> new float[] {x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1};
            case "east" -> new float[] {x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0};
            case "west" -> new float[] {x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1};
            case "up" -> new float[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
            default -> new float[] {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1};
        };
    }

    /** The hooks numbered in the model's order: the tiers from the bottom, then the top. */
    private List<FirModel.Hook> indexed() {
        List<FirModel.Hook> out = new ArrayList<>();
        for (FirModel.Hook hook : hooks) {
            out.add(new FirModel.Hook(hook.id(), out.size(), hook.bone(), hook.root(), hook.position(), hook.tier(), hook.leverage()));
        }
        return out;
    }

    private float jitter(float amount) {
        return (random.nextFloat() * 2.0F - 1.0F) * amount;
    }

    private static float lerp(float a, float b, float share) {
        return a + (b - a) * share;
    }
}
