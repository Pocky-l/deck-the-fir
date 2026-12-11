package com.pockyl.deck_the_fir.tree;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One fir, as {@link FirGen} grew it from its seed: x and z centred on the trunk, y up from the floor of the stand block, 16
 * pixels to a block, front towards -z. Bones keep their rest turn; the quads of a bone are in model space before any turn, so
 * a bone's matrix is all that moves them. The same seed and size give the same tree on the client and the server.
 */
public final class FirModel {
    /** Every inner and tip needle spray has a snowy copy this many texture rows below it on {@code fir_tree.png}. */
    public static final int SNOW_ROWS = 37;

    private record Key(long seed, FirSize size) {
    }

    /** Grown trees by seed and size: a world rarely has more firs than this in sight. */
    private static final int CACHE = 64;
    private static final Map<Key, FirModel> GROWN = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, FirModel> eldest) {
            return size() > CACHE;
        }
    };

    private final long seed;
    private final FirSize size;
    private final List<Bone> bones;
    private final Map<String, Bone> byName;
    private final List<Hook> hooks;
    private final Map<String, Hook> hooksById;
    private final List<Limb> limbs;

    FirModel(long seed, FirSize size, List<Bone> bones, List<Hook> hooks, List<Limb> limbs) {
        this.seed = seed;
        this.size = size;
        this.bones = Collections.unmodifiableList(bones);
        Map<String, Bone> names = new LinkedHashMap<>();
        bones.forEach(bone -> names.put(bone.name, bone));
        this.byName = Collections.unmodifiableMap(names);
        this.hooks = Collections.unmodifiableList(hooks);
        Map<String, Hook> ids = new LinkedHashMap<>();
        hooks.forEach(hook -> ids.put(hook.id, hook));
        this.hooksById = Collections.unmodifiableMap(ids);
        this.limbs = Collections.unmodifiableList(limbs);
    }

    /** The fir of {@code size} grown from {@code seed}. */
    public static FirModel of(long seed, FirSize size) {
        synchronized (GROWN) {
            return GROWN.computeIfAbsent(new Key(seed, size), key -> FirGen.grow(key.seed, key.size));
        }
    }

    public long seed() {
        return seed;
    }

    public FirSize size() {
        return size;
    }

    /** The limbs that carry hooks, from the bottom tier up: where garlands and lights are laid. */
    public List<Limb> limbs() {
        return limbs;
    }

    /** Bones with every parent before its children. */
    public List<Bone> bones() {
        return bones;
    }

    public Bone bone(String name) {
        return byName.get(name);
    }

    /** Every hook in the model's order: the tiers from the bottom, then the top. */
    public List<Hook> hooks() {
        return hooks;
    }

    public Hook hook(String id) {
        return hooksById.get(id);
    }

    /** One part of the rig: turns about {@code pivot}, after its parent. */
    public static final class Bone {
        public final int index;
        public final String name;
        public final Bone parent;
        /** Pixels, model space. */
        public final Vector3f pivot;
        /** Rest turn, degrees about x, y, z (applied x first, then y, then z). */
        public final Vector3f rotation;
        public final List<Quad> quads = new ArrayList<>();
        /** A twig or a fill sprig: fine detail a far tree goes without. */
        public final boolean detail;
        /** A limb, twig or fill sprig: its needle sprays have snowy copies ({@link #SNOW_ROWS}); the body's do not. */
        public final boolean snowable;

        Bone(int index, String name, Bone parent, Vector3f pivot, Vector3f rotation) {
            this.index = index;
            this.name = name;
            this.detail = name.startsWith("f") || name.contains("_s");
            this.snowable = name.startsWith("b") || name.startsWith("f");
            this.parent = parent;
            this.pivot = pivot;
            this.rotation = rotation;
        }

        /** How many bones up to the root: a branch's yaw bone is one below the trunk. */
        public int depth() {
            int depth = 0;
            for (Bone b = parent; b != null; b = b.parent) {
                depth++;
            }
            return depth;
        }
    }

    /**
     * A textured face: four corners counter-clockwise seen from the front, in model pixels; texture coordinates as shares of
     * the sheet; the normal it faces at rest.
     */
    public record Quad(float[] positions, float[] uvs, Vector3f normal) {
    }

    /**
     * A place an ornament hangs from: the end of a limb, the end of a side twig, or the top. {@code root} is the bone the
     * branch bends at near the trunk (its limb's inner bone, shared by the limb's twigs), {@code leverage} how much of a load
     * here bends it (1 at a limb's end, less nearer the trunk).
     */
    public record Hook(String id, int index, Bone bone, Bone root, Vector3f position, int tier, float leverage) {
        public boolean isTop() {
            return tier < 0;
        }
    }

    /** The bone's turn about its pivot, as a matrix in model pixels; {@code extra} degrees are added to its rest turn. */
    public static Matrix4f local(Bone bone, float extraX, float extraY, float extraZ, Matrix4f out) {
        return out.translation(bone.pivot)
                .rotateZ((float) Math.toRadians(bone.rotation.z + extraZ))
                .rotateY((float) Math.toRadians(bone.rotation.y + extraY))
                .rotateX((float) Math.toRadians(bone.rotation.x + extraX))
                .translate(-bone.pivot.x, -bone.pivot.y, -bone.pivot.z);
    }

    /**
     * A limb out of the trunk, for laying things along: its bones from the trunk out, and points on it in the bones' own
     * space ({@code points[i]} on {@code bones[i]}): the root at the trunk, the joint, the tip.
     */
    public record Limb(int tier, float yaw, Bone[] bones, Vector3f[] points, float length) {
    }
}
