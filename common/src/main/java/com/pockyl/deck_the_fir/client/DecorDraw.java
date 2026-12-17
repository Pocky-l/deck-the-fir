package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.tree.Decor;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirPose;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/**
 * Draws what the tree is dressed in ({@link Decor}): string lights, tinsel, beads, tinsel rain and snow. Everything is laid
 * over the tree's own limbs at points that ride their bones, so it bobs and sways with the branches; what is put on grows
 * along the tree from the bottom up, and the lights play by their mode. Model pixels throughout, as {@link FirRenderer}.
 */
final class DecorDraw {
    static final ResourceLocation TEXTURE = DeckTheFir.id("textures/entity/fir_decor.png");
    private static final float TEX = 32.0F;
    /** Seconds a decoration takes to grow over the whole tree once it is put on. */
    private static final float REVEAL = 1.6F;
    /** Seconds a decoration taken off takes to wind back down the tree. */
    private static final float UNWIND = 0.7F;
    /** Pixels between two samples of a draped line. */
    private static final float STEP = 1.1F;
    /** Under this many screen pixels to a model pixel the draped lines are sampled half as close, and rain hangs straight. */
    private static final float COARSE = 2.0F;
    /** Screen pixels a bead must be across to be a round ball rather than a little box. */
    private static final float ROUND_BEAD = 4.0F;
    /** Screen pixels a model pixel must take for the bulbs' sockets to show. */
    private static final float SOCKETS = 2.5F;
    private static final int WIRE = 0x1F3A1C;
    /** The bulbs' sockets: the wire's green, a step lighter, so they show against the needles. */
    private static final int SOCKET = 0x30502A;
    /**
     * Under a shader pack: how much richer a bulb's colour is drawn, and how far its core goes from that colour to white.
     * Packs pale the colour of what gives light (bloom, tone mapping; Photon takes its square root), so a bulb drawn in the
     * palette's own colour comes out pastel.
     */
    private static final float PACK_SATURATION = 1.35F;
    private static final float CORE_WHITE = 0.4F;
    private static final int GLOW_SEGMENTS = 8;
    private static final float[] GLOW_COS = new float[GLOW_SEGMENTS + 1];
    private static final float[] GLOW_SIN = new float[GLOW_SEGMENTS + 1];

    static {
        for (int i = 0; i <= GLOW_SEGMENTS; i++) {
            GLOW_COS[i] = (float) Math.cos(Math.PI * 2.0 * i / GLOW_SEGMENTS);
            GLOW_SIN[i] = (float) Math.sin(Math.PI * 2.0 * i / GLOW_SEGMENTS);
        }
    }

    private DecorDraw() {
    }

    /** A point that rides a bone: in the model's rest space, moved by the bone's matrix. */
    record Anchor(int bone, Vector3f local) {
    }

    /**
     * A line draped from anchor to anchor, sagging between them by {@code sag} of each span's length and bowed {@code bulge}
     * pixels out from the trunk in the middle of a span, so it lies over the needles rather than through them.
     */
    static final class Path {
        final Anchor[] anchors;
        final float sag;
        final float bulge;
        final boolean closed;
        final Vector3f[] at;

        Path(List<Anchor> anchors, float sag, float bulge, boolean closed) {
            this.anchors = anchors.toArray(new Anchor[0]);
            this.sag = sag;
            this.bulge = bulge;
            this.closed = closed && anchors.size() > 2;
            this.at = new Vector3f[this.anchors.length];
            for (int i = 0; i < at.length; i++) {
                at[i] = new Vector3f();
            }
        }
    }

    /** One strand of tinsel rain under a limb. */
    record Strand(Anchor top, float length, float phase, int color) {
    }

    /** A needle bone snow lies on, and the middle of its sprays ({@code x}, {@code y}, bone space), where it settles from. */
    record Snow(int bone, float x, float y) {
    }

    /** One decoration's shape on one tree, built from the tree and the decoration's settings; again when either changes. */
    static final class Built {
        Decor.Piece piece;
        /** When it began to grow over the tree; below 0: it is simply there. */
        float since = -1.0F;
        /** When it was taken off; below 0: it is on. */
        float gone = -1.0F;
        List<Path> paths = List.of();
        List<Anchor> bulbs = List.of();
        List<Strand> rain = List.of();
        List<Snow> snow = List.of();

        /** How far it has grown over the tree, 0 to 1; one taken off winds back from the top. */
        float grown(float time) {
            if (gone >= 0.0F) {
                return Math.max(0.0F, 1.0F - (time - gone) / UNWIND);
            }
            return since < 0.0F ? 1.0F : Math.min(1.0F, Math.max(0.0F, (time - since) / REVEAL));
        }
    }

    /** The decorations of one tree, by id, in the order they were added. */
    static final class Shapes {
        private FirModel model;
        private boolean seen;
        final Map<Integer, Built> built = new LinkedHashMap<>();
    }

    /** The decoration the cursor is over on the panel, drawn fully lit so the player sees which one it is; 0 for none. */
    static int highlight;

    /** The kinds in the order they are drawn: what lies on the needles first, the lights over everything. */
    private static final Decor.Kind[] ORDER = {Decor.Kind.SNOW, Decor.Kind.RAIN, Decor.Kind.GARLAND, Decor.Kind.BEADS, Decor.Kind.LIGHTS};

    // --- Building -------------------------------------------------------------------------------------------------------

    static void update(Shapes shapes, FirTreeBlockEntity tree, TreeMotion motion) {
        FirModel model = motion.pose.model();
        if (shapes.model != model) {
            shapes.model = model;
            shapes.built.clear();
        }
        float time = motion.time;
        Set<Integer> on = new HashSet<>();
        for (Decor.Piece piece : tree.decor().pieces()) {
            on.add(piece.id());
            Built built = shapes.built.get(piece.id());
            if (built != null && built.gone < 0.0F && piece.equals(built.piece)) {
                continue;
            }
            if (built == null || built.gone >= 0.0F) {
                // Put on: it grows over the tree from the bottom up. Seen for the first time: it is simply there.
                built = new Built();
                built.since = shapes.seen ? time : -1.0F;
                shapes.built.remove(piece.id());
                shapes.built.put(piece.id(), built);
            } else if (built.piece.style() != piece.style()) {
                built.since = time;
            }
            if (!piece.laidAs(built.piece)) {
                build(built, model, piece);
            }
            built.piece = piece;
        }
        Iterator<Built> all = shapes.built.values().iterator();
        while (all.hasNext()) {
            Built built = all.next();
            if (!on.contains(built.piece.id())) {
                if (built.gone < 0.0F) {
                    built.gone = time;
                } else if (built.grown(time) <= 0.0F) {
                    all.remove();
                }
            }
        }
        shapes.seen = true;
    }

    private static void build(Built built, FirModel model, Decor.Piece piece) {
        TreeMap<Integer, List<FirModel.Limb>> every = tiers(model);
        TreeMap<Integer, List<FirModel.Limb>> band = band(every, piece);
        // A line laid again from another place round the trunk hangs a little lower, so two of them never lie on each other.
        float apart = Math.floorMod(piece.turn() - piece.kind().phase, 360) / 360.0F;
        // A line winds more often round a taller tree, or its turns would lie far apart.
        float wound = model.size().windings();
        built.paths = List.of();
        built.bulbs = List.of();
        built.rain = List.of();
        built.snow = List.of();
        switch (piece.kind()) {
            case LIGHTS -> {
                switch (piece.style()) {
                    case Decor.SPIRAL -> built.paths = List.of(spiral(every, band, piece.turn(), 3.0F * wound, 0.86F, 0.18F));
                    case Decor.SWAGS -> built.paths = swags(every, band, 0, 1, 0.94F - apart * 0.1F, 0.32F + apart * 0.16F);
                    case Decor.STRANDS -> built.paths = strands(model, every, band, 2 + 2 * model.size().blocks, piece.turn());
                    default -> built.bulbs = tips(band, piece.amount(), apart);
                }
            }
            case GARLAND -> built.paths = piece.style() == Decor.SPIRAL ? List.of(spiral(every, band, piece.turn(), 2.5F * wound, 0.8F, 0.22F))
                    : swags(every, band, 0, 2, 0.9F - apart * 0.1F, 0.42F + apart * 0.16F);
            case BEADS -> built.paths = piece.style() == Decor.SPIRAL ? List.of(spiral(every, band, piece.turn(), 3.5F * wound, 0.9F, 0.16F))
                    : swags(every, band, 1, 2, 0.96F - apart * 0.1F, 0.38F + apart * 0.16F);
            case RAIN -> built.rain = rain(model, band, piece);
            case SNOW -> {
                FirPose rest = piece.whole() ? null : new FirPose(model);
                built.snow = snow(model, piece.amount(), rest, rest == null ? null : heights(rest, every, band));
            }
        }
    }

    /** The limbs by tier, from the bottom. */
    private static TreeMap<Integer, List<FirModel.Limb>> tiers(FirModel model) {
        TreeMap<Integer, List<FirModel.Limb>> tiers = new TreeMap<>();
        for (FirModel.Limb limb : model.limbs()) {
            tiers.computeIfAbsent(limb.tier(), t -> new ArrayList<>()).add(limb);
        }
        return tiers;
    }

    /** The tiers of a decoration's band, from the bottom: at least the one nearest its middle. */
    static TreeMap<Integer, List<FirModel.Limb>> band(TreeMap<Integer, List<FirModel.Limb>> every, Decor.Piece piece) {
        if (piece.whole()) {
            return every;
        }
        TreeMap<Integer, List<FirModel.Limb>> band = new TreeMap<>();
        int i = 0;
        int nearest = every.firstKey();
        int off = Integer.MAX_VALUE;
        for (Map.Entry<Integer, List<FirModel.Limb>> tier : every.entrySet()) {
            int at = Decor.tierShare(i++, every.size());
            if (at >= piece.from() && at <= piece.to()) {
                band.put(tier.getKey(), tier.getValue());
            }
            int d = Math.abs(at * 2 - piece.from() - piece.to());
            if (d < off) {
                off = d;
                nearest = tier.getKey();
            }
        }
        if (band.isEmpty()) {
            band.put(nearest, every.get(nearest));
        }
        return band;
    }

    /** The heights (rest pixels) a band covers: from halfway to the tier under it to halfway to the tier over it. */
    private static float[] heights(FirPose rest, TreeMap<Integer, List<FirModel.Limb>> every, TreeMap<Integer, List<FirModel.Limb>> band) {
        int low = band.firstKey();
        int high = band.lastKey();
        Integer under = every.lowerKey(low);
        Integer over = every.higherKey(high);
        float bottom = under == null ? -Float.MAX_VALUE : (height(rest, every.get(under)) + height(rest, every.get(low))) * 0.5F;
        float top = over == null ? Float.MAX_VALUE : (height(rest, every.get(over)) + height(rest, every.get(high))) * 0.5F;
        return new float[] {bottom, top};
    }

    /** How high a tier's limbs leave the trunk, at rest. */
    private static float height(FirPose rest, List<FirModel.Limb> tier) {
        FirModel.Limb limb = tier.get(0);
        return rest.matrix(limb.bones()[1]).transformPosition(new Vector3f(limb.points()[0])).y;
    }

    /** A point {@code share} of the way out along a limb, {@code lift} pixels above its middle and {@code side} to its side. */
    private static Anchor on(FirModel.Limb limb, float share, float lift, float side) {
        Vector3f root = limb.points()[0];
        Vector3f joint = limb.points()[1];
        Vector3f tip = limb.points()[2];
        float x = root.x + (tip.x - root.x) * share;
        FirModel.Bone bone = x <= joint.x ? limb.bones()[1] : limb.bones()[2];
        return new Anchor(bone.index, new Vector3f(x, root.y + lift, side));
    }

    private static float around(float degrees) {
        float d = degrees % 360.0F;
        return d < 0.0F ? d + 360.0F : d;
    }

    /**
     * One line winding round the tree from the band's bottom tier to its top, limb to limb, {@code turns} times over the whole
     * tree: each tier takes the limbs in its share of the turn, so the line climbs evenly, and a band takes its part of the
     * same helix.
     */
    private static Path spiral(TreeMap<Integer, List<FirModel.Limb>> every, TreeMap<Integer, List<FirModel.Limb>> band, float phase,
            float turns, float share, float sag) {
        float step = turns * 360.0F / Math.max(1, every.size());
        List<Anchor> anchors = new ArrayList<>();
        int t = every.headMap(band.firstKey()).size();
        for (List<FirModel.Limb> limbs : band.values()) {
            float from = phase + t * step;
            List<FirModel.Limb> passed = new ArrayList<>();
            for (FirModel.Limb limb : limbs) {
                if (step >= 360.0F || around(limb.yaw() - from) < step) {
                    passed.add(limb);
                }
            }
            if (passed.isEmpty()) {
                passed.add(limbs.stream().min(Comparator.comparingDouble(limb -> Math.min(around(limb.yaw() - from), 360.0F - around(limb.yaw() - from)))).orElseThrow());
            }
            passed.sort(Comparator.comparingDouble(limb -> around(limb.yaw() - from)));
            for (FirModel.Limb limb : passed) {
                anchors.add(on(limb, share, 0.9F, 0.0F));
            }
            t++;
        }
        // A band of a single tier gets a whole ring of it: a short line round one tier, not a single limb.
        if (anchors.size() < 3 && band.size() == 1) {
            List<FirModel.Limb> limbs = new ArrayList<>(band.firstEntry().getValue());
            limbs.sort(Comparator.comparingDouble(limb -> around(limb.yaw() - phase)));
            anchors.clear();
            for (FirModel.Limb limb : limbs) {
                anchors.add(on(limb, share, 0.9F, 0.0F));
            }
        }
        return new Path(anchors, sag, 1.5F, false);
    }

    /**
     * A ring of drapes round every {@code every}-th tier of the band from {@code first}: limb end to limb end, sagging between.
     * A band too narrow for that takes each of its tiers.
     */
    private static List<Path> swags(TreeMap<Integer, List<FirModel.Limb>> all, TreeMap<Integer, List<FirModel.Limb>> band, int first,
            int every, float share, float sag) {
        List<Path> rings = new ArrayList<>();
        int last = all.lastKey();
        for (int pass = 0; pass < 2 && rings.isEmpty(); pass++) {
            for (Map.Entry<Integer, List<FirModel.Limb>> tier : band.entrySet()) {
                int t = tier.getKey();
                if (pass == 0 && (t < first || (t - first) % every != 0 || (t == last && all.size() > 3 && band.size() > 1))) {
                    continue;
                }
                List<FirModel.Limb> limbs = new ArrayList<>(tier.getValue());
                limbs.sort(Comparator.comparingDouble(limb -> around(limb.yaw())));
                List<Anchor> anchors = new ArrayList<>();
                for (FirModel.Limb limb : limbs) {
                    anchors.add(on(limb, share, 0.9F, 0.0F));
                }
                rings.add(new Path(anchors, sag, 0.8F, true));
            }
        }
        return rings;
    }

    /**
     * Strands falling down the cone from under the top (or from the band's top tier), each over the limb end nearest its line, a
     * little turned per tier.
     */
    private static List<Path> strands(FirModel model, TreeMap<Integer, List<FirModel.Limb>> every, TreeMap<Integer, List<FirModel.Limb>> band,
            int count, float turn) {
        FirModel.Hook top = model.hook("top");
        boolean fromTop = band.lastKey().equals(every.lastKey());
        List<Path> strands = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            List<Anchor> anchors = new ArrayList<>();
            if (fromTop) {
                anchors.add(new Anchor(top.bone().index, new Vector3f(top.position()).sub(0.0F, 3.0F, 0.0F)));
            }
            int t = 0;
            for (List<FirModel.Limb> limbs : band.descendingMap().values()) {
                float line = turn + k * 360.0F / count + t * 5.0F;
                FirModel.Limb nearest = limbs.stream().min(Comparator.comparingDouble(
                        limb -> Math.min(around(limb.yaw() - line), 360.0F - around(limb.yaw() - line)))).orElseThrow();
                anchors.add(on(nearest, 0.95F, 0.6F, 0.0F));
                t++;
            }
            if (anchors.size() > 1) {
                strands.add(new Path(anchors, 0.18F, 0.6F, false));
            }
        }
        return strands;
    }

    /** Bulbs clipped on the band's limbs: at every end, and further in for more; a second such string a little further in. */
    private static List<Anchor> tips(TreeMap<Integer, List<FirModel.Limb>> band, int amount, float apart) {
        List<Anchor> bulbs = new ArrayList<>();
        float in = apart > 0.0F ? 0.08F : 0.0F;
        for (List<FirModel.Limb> limbs : band.values()) {
            for (FirModel.Limb limb : limbs) {
                bulbs.add(on(limb, 0.97F - in, 1.0F, 0.0F));
                if (amount >= 2) {
                    bulbs.add(on(limb, 0.62F - in, 1.3F, 0.0F));
                }
                if (amount >= 3) {
                    bulbs.add(on(limb, 0.36F - in * 0.5F, 1.4F, 0.0F));
                }
            }
        }
        return bulbs;
    }

    private static List<Strand> rain(FirModel model, TreeMap<Integer, List<FirModel.Limb>> band, Decor.Piece piece) {
        Random random = new Random(model.seed() ^ 0x5EEDL ^ (long) piece.turn() * 0x9E37L);
        int each = RAIN_EACH[piece.amount() - 1];
        boolean longer = piece.style() == 1;
        List<Strand> strands = new ArrayList<>();
        int colour = 0;
        for (List<FirModel.Limb> limbs : band.values()) {
            for (FirModel.Limb limb : limbs) {
                for (int i = 0; i < each; i++) {
                    float share = 0.35F + random.nextFloat() * 0.63F;
                    float side = (random.nextFloat() * 2.0F - 1.0F) * 1.7F;
                    // From six tenths to the whole of the style's length, so the strands never line up like a comb.
                    float length = (longer ? 9.5F : 4.5F) * (0.6F + random.nextFloat() * 0.4F);
                    strands.add(new Strand(on(limb, share, -0.7F, side), length, random.nextFloat() * 6.2832F, colour++));
                }
            }
        }
        return strands;
    }

    /**
     * The needle bones of the limbs, sprigs and twigs that snow lies on, some left bare, more of them with less snow: it lies
     * in patches, never as a coat of paint. With {@code heights}, only the bones between those two heights.
     */
    private static List<Snow> snow(FirModel model, int amount, FirPose rest, float[] heights) {
        float bare = new float[] {0.4F, 0.22F, 0.1F}[amount - 1];
        Random random = new Random(model.seed() ^ 0x5A0F1L);
        List<Snow> snow = new ArrayList<>();
        Vector3f at = new Vector3f();
        for (FirModel.Bone bone : model.bones()) {
            if (bone.quads.isEmpty() || !bone.snowable || random.nextFloat() < bare) {
                continue;
            }
            float x = 0.0F;
            float y = 0.0F;
            int corners = 0;
            for (FirModel.Quad quad : bone.quads) {
                float[] p = quad.positions();
                for (int i = 0; i < 4; i++) {
                    x += p[i * 3];
                    y += p[i * 3 + 1];
                    corners++;
                }
            }
            x /= corners;
            y /= corners;
            if (heights != null) {
                rest.matrix(bone).transformPosition(at.set(x, y, 0.0F));
                if (at.y < heights[0] || at.y > heights[1]) {
                    continue;
                }
            }
            snow.add(new Snow(bone.index, x, y));
        }
        return snow;
    }

    // --- Drawing --------------------------------------------------------------------------------------------------------

    private static float[] samples = new float[3 * 512];
    private static float[] arcs = new float[512];
    private static float[] sides = new float[3 * 512];
    private static float[] others = new float[3 * 512];
    private static final Vector3f a = new Vector3f();
    private static final Vector3f b = new Vector3f();
    private static final Vector3f point = new Vector3f();
    private static final Vector3f normal = new Vector3f();
    private static final Vector3f right = new Vector3f();
    private static final Vector3f up = new Vector3f();
    private static final Vector3f toward = new Vector3f();
    private static final Quaternionf back = new Quaternionf();
    /** The light of the tree's blocks, bottom to top, for the frame being drawn. */
    private static int[] parts = new int[1];
    /** Screen pixels a model pixel takes, and whether the eye is where the frame is seen from ({@link QuadBatch#fromEye}). */
    private static float sharp;
    private static boolean fromEye;
    /** Whether a shader pack draws the world: the lights are drawn its way then ({@link FirRenderTypes}). */
    private static boolean pack;
    /** The bulbs of the frame: x, y, z and number each. */
    private static float[] bulbs = new float[4 * 256];
    private static int bulbCount;
    private static final int[] RAIN_EACH = {3, 4, 5};
    private static final float[] LIGHT_GAPS = {4.4F, 3.1F, 2.2F};
    /** The tinsel being drawn, for {@link #TINSEL}. */
    private static Decor.Piece tinselLayer;
    private static float tinselTime;
    /**
     * Several colours run in turns along the garland, each plane turning to the next colour a little further on, so they
     * twist round each other like a rope. The foil shimmers as the light moves on it, each plane to its own beat, and now and
     * then a piece flashes.
     */
    private static final PieceColour TINSEL = new PieceColour() {
        @Override
        public int at(int i, int k) {
            return colour(tinselLayer, (int) ((arcs[i] + k * 1.3F) / 4.0F));
        }

        @Override
        public float brightness(int i, int k) {
            float wave = (float) Math.sin(tinselTime * 3.1F + arcs[i] * 1.7F + k * 2.1F);
            float flash = (float) Math.sin(tinselTime * 1.9F + arcs[i] * 0.83F + k * 4.4F);
            return 0.8F + 0.22F * wave + (flash > 0.94F ? 0.45F : 0.0F);
        }
    };

    /**
     * Draws the tree's decorations; the pose is in the model's pixels. {@code lights} is the light of the tree's
     * blocks, {@code glows} how strongly glows shine (dimmer by day), {@code detail} false for a far tree, which goes
     * without beads and rain; {@code sharpness} is how many screen pixels one of the model takes.
     */
    static void draw(FirTreeBlockEntity tree, TreeMotion motion, PoseStack poses, MultiBufferSource buffers, int[] lights, float glows,
            boolean detail, float sharpness, Direction facing, Camera camera) {
        // Set again by the snow below each frame, so it goes with the snow (drawn from it on the next frame).
        motion.snowy.clear();
        Shapes shapes = motion.decor;
        update(shapes, tree, motion);
        if (shapes.built.isEmpty()) {
            return;
        }
        parts = lights;
        float time = motion.time;
        cameraAxes(camera, facing);
        sharp = sharpness;
        fromEye = QuadBatch.fromEye();
        pack = ShaderPass.inUse();
        Matrix4f pose = poses.last().pose();
        poses.last().normal().transform(normal.set(0.0F, 1.0F, 0.0F));
        for (Decor.Kind kind : ORDER) {
            for (Built built : shapes.built.values()) {
                if (built.piece.kind() != kind) {
                    continue;
                }
                Decor.Piece piece = built.piece;
                float grown = built.grown(time);
                // The one the panel's cursor is over shines out, so the player sees which it is.
                int light = piece.id() == highlight ? LightTexture.FULL_BRIGHT : lights[0];
                if (kind == Decor.Kind.SNOW) {
                    drawSnow(motion, built.snow, grown);
                    continue;
                }
                // Asked again for every decoration: the lights' glow is another buffer, which may end this one's batch.
                QuadBatch.model(buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)));
                QuadBatch.normal(normal);
                switch (kind) {
                    case RAIN -> {
                        if (detail) {
                            drawRain(motion, pose, light, built.rain, piece, grown, time);
                        }
                    }
                    case GARLAND -> drawTinsel(motion, pose, light, built.paths, piece, grown, time);
                    case BEADS -> {
                        if (detail) {
                            drawBeads(motion, pose, light, built.paths, piece, grown);
                        }
                    }
                    case LIGHTS -> drawLights(motion, buffers, pose, light, built.paths, built.bulbs, piece, grown, time,
                            piece.id() == highlight ? 1.0F : glows);
                    default -> {
                    }
                }
                QuadBatch.end();
            }
        }
    }

    /** The camera's right, up and forward, in the model's own space. */
    private static void cameraAxes(Camera camera, Direction facing) {
        back.rotationY((float) Math.toRadians(-TreeMotion.turn(facing)));
        back.transform(right.set(camera.getLeftVector()).negate());
        back.transform(up.set(camera.getUpVector()));
        back.transform(toward.set(camera.getLookVector()));
    }

    /**
     * Samples a path into {@link #samples} (a point every {@link #STEP} pixels, the sag of each span drawn as a soft curve)
     * with the arc length to each in {@link #arcs}; returns how many, cut where {@code grown} of the whole length ends.
     */
    private static int sample(Path path, TreeMotion motion, float grown) {
        int n = path.anchors.length;
        if (n < 2) {
            return 0;
        }
        for (int i = 0; i < n; i++) {
            Anchor anchor = path.anchors[i];
            motion.pose.matrix(motion.pose.model().bones().get(anchor.bone())).transformPosition(path.at[i].set(anchor.local()));
        }
        float step = sharp < COARSE ? STEP * 2.0F : STEP;
        int spans = path.closed ? n : n - 1;
        int count = 0;
        float arc = 0.0F;
        for (int i = 0; i < spans; i++) {
            Vector3f from = path.at[i];
            Vector3f to = path.at[(i + 1) % n];
            float length = from.distance(to);
            int steps = Math.max(2, (int) Math.ceil(length / step));
            boolean last = i == spans - 1;
            for (int j = 0; j <= (last ? steps : steps - 1); j++) {
                float s = j / (float) steps;
                float x = from.x + (to.x - from.x) * s;
                float y = from.y + (to.y - from.y) * s - path.sag * length * 4.0F * s * (1.0F - s);
                float z = from.z + (to.z - from.z) * s;
                float out = (float) Math.sqrt(x * x + z * z);
                if (path.bulge > 0.0F && out > 0.01F) {
                    float bow = path.bulge * 4.0F * s * (1.0F - s) / out;
                    x += x * bow;
                    z += z * bow;
                }
                if (count > 0) {
                    float dx = x - samples[(count - 1) * 3];
                    float dy = y - samples[(count - 1) * 3 + 1];
                    float dz = z - samples[(count - 1) * 3 + 2];
                    arc += (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                ensure(count + 1);
                samples[count * 3] = x;
                samples[count * 3 + 1] = y;
                samples[count * 3 + 2] = z;
                arcs[count] = arc;
                count++;
            }
        }
        if (grown < 1.0F) {
            float end = arc * grown;
            int kept = 0;
            while (kept < count && arcs[kept] <= end) {
                kept++;
            }
            count = kept;
        }
        // The two ways across the line at every sample: level and sideways, and the one square to both.
        for (int i = 0; i < count; i++) {
            int p = Math.max(0, i - 1);
            int q = Math.min(count - 1, i + 1);
            a.set(samples[q * 3] - samples[p * 3], samples[q * 3 + 1] - samples[p * 3 + 1], samples[q * 3 + 2] - samples[p * 3 + 2]);
            if (a.lengthSquared() < 1.0E-6F) {
                a.set(1.0F, 0.0F, 0.0F);
            }
            a.normalize();
            b.set(a).cross(0.0F, 1.0F, 0.0F);
            if (b.lengthSquared() < 0.09F) {
                b.set(a).cross(1.0F, 0.0F, 0.0F);
            }
            b.normalize();
            sides[i * 3] = b.x;
            sides[i * 3 + 1] = b.y;
            sides[i * 3 + 2] = b.z;
            b.cross(a);
            b.normalize();
            others[i * 3] = b.x;
            others[i * 3 + 1] = b.y;
            others[i * 3 + 2] = b.z;
        }
        return count;
    }

    private static void ensure(int size) {
        if (size > arcs.length) {
            int grow = Math.max(size, arcs.length * 2);
            samples = java.util.Arrays.copyOf(samples, grow * 3);
            arcs = java.util.Arrays.copyOf(arcs, grow);
            sides = java.util.Arrays.copyOf(sides, grow * 3);
            others = java.util.Arrays.copyOf(others, grow * 3);
        }
    }

    /**
     * A ribbon along the samples, in {@code planes} planes round the line (2: crossed, 3: a star), {@code width} pixels across;
     * {@code colour} gives each piece its colour and brightness.
     */
    private static void ribbon(Matrix4f pose, int count, int planes, float width, float u0, float uPerPixel, float v0, float v1, int light,
            PieceColour colour) {
        float half = width / 2.0F;
        for (int k = 0; k < planes; k++) {
            float angle = (float) (Math.PI * k / planes);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            for (int i = 0; i + 1 < count; i++) {
                int shade = QuadBatch.colour(colour.at(i, k), colour.brightness(i, k));
                // The texture does not repeat: each piece takes its own stretch of the strip, wrapped by hand.
                float ua = uPerPixel == 0.0F ? u0 : (arcs[i] * uPerPixel + k * 0.3F) % 1.0F;
                float ub = uPerPixel == 0.0F ? u0 : Math.min(1.0F, ua + (arcs[i + 1] - arcs[i]) * uPerPixel);
                corner(pose, i, cos, sin, -half, ua, v0, shade, light);
                corner(pose, i, cos, sin, half, ua, v1, shade, light);
                corner(pose, i + 1, cos, sin, half, ub, v1, shade, light);
                corner(pose, i + 1, cos, sin, -half, ub, v0, shade, light);
            }
        }
    }

    /** What colour and brightness each piece of a ribbon has: piece {@code i} of plane {@code k}. */
    private interface PieceColour {
        int at(int i, int k);

        default float brightness(int i, int k) {
            return 1.0F;
        }
    }

    private static void corner(Matrix4f pose, int i, float cos, float sin, float off, float u, float v, int shade, int light) {
        float nx = sides[i * 3] * cos + others[i * 3] * sin;
        float ny = sides[i * 3 + 1] * cos + others[i * 3 + 1] * sin;
        float nz = sides[i * 3 + 2] * cos + others[i * 3 + 2] * sin;
        vertex(pose, samples[i * 3] + nx * off, samples[i * 3 + 1] + ny * off, samples[i * 3 + 2] + nz * off, shade, u, v, light);
    }

    private static void vertex(Matrix4f pose, float x, float y, float z, int shade, float u, float v, int light) {
        pose.transformPosition(point.set(x, y, z));
        QuadBatch.vertex(point.x, point.y, point.z, shade, u, v, lightAt(y, light));
    }

    /** The light at {@code y} model pixels up the tree: each of its blocks has its own (under a roof edge the top is darker than the foot). */
    private static int lightAt(float y, int light) {
        return light == LightTexture.FULL_BRIGHT ? light : parts[Math.max(0, Math.min(parts.length - 1, (int) (y / 16.0F)))];
    }

    /**
     * Brightness of a shaded box's faces, in {@link #box}'s order (north, south, west, east, up, down): lit from above and
     * the same all round, so a small round thing never reads as a cube with a dark side.
     */
    private static final float[] FACE_SHADE = {0.86F, 0.86F, 0.86F, 0.86F, 1.0F, 0.6F};

    /**
     * A small box round {@code (x, y, z)}, every face the eye can see showing the sprite at {@code [u0, v0, u1, v1]} (texture pixels);
     * {@code shaded}: lighter on top and darker underneath (things lit from outside), else even (glass lit from inside).
     */
    private static void box(Matrix4f pose, float x, float y, float z, float hx, float hy, float hz, float u0, float v0, float u1, float v1,
            int rgb, float bright, int light, boolean shaded) {
        pose.transformPosition(point.set(x, y, z));
        float px = point.x;
        float py = point.y;
        float pz = point.z;
        // Half the box along each of its own axes, as the eye sees it.
        float ax = pose.m00() * hx;
        float ay = pose.m01() * hx;
        float az = pose.m02() * hx;
        float bx = pose.m10() * hy;
        float by = pose.m11() * hy;
        float bz = pose.m12() * hy;
        float cx = pose.m20() * hz;
        float cy = pose.m21() * hz;
        float cz = pose.m22() * hz;
        int shown = ALL_FACES;
        if (fromEye) {
            float slack = FirRenderer.EDGE_ON * (float) Math.sqrt(px * px + py * py + pz * pz);
            shown = sides(px * cx + py * cy + pz * cz, cx * cx + cy * cy + cz * cz, slack)
                    | sides(px * ax + py * ay + pz * az, ax * ax + ay * ay + az * az, slack) << 2
                    | Integer.reverse(sides(px * bx + py * by + pz * bz, bx * bx + by * by + bz * bz, slack)) >>> 30 << 4;
        }
        for (int i = 0; i < 8; i++) {
            float sx = (i & 1) == 0 ? -1.0F : 1.0F;
            float sy = (i & 2) == 0 ? -1.0F : 1.0F;
            float sz = (i & 4) == 0 ? -1.0F : 1.0F;
            corners[i * 3] = px + ax * sx + bx * sy + cx * sz;
            corners[i * 3 + 1] = py + ay * sx + by * sy + cy * sz;
            corners[i * 3 + 2] = pz + az * sx + bz * sy + cz * sz;
        }
        int low = lightAt(y - hy, light);
        int high = lightAt(y + hy, light);
        for (int f = 0; f < 6; f++) {
            if ((shown >> f & 1) == 0) {
                continue;
            }
            int shade = QuadBatch.colour(rgb, shaded ? bright * FACE_SHADE[f] : bright);
            for (int c = 0; c < 4; c++) {
                int at = FACES[f * 4 + c];
                QuadBatch.vertex(corners[at * 3], corners[at * 3 + 1], corners[at * 3 + 2], shade, (c < 2 ? u0 : u1) / TEX,
                        (c == 1 || c == 2 ? v0 : v1) / TEX, (at & 2) == 0 ? low : high);
            }
        }
    }

    private static final int ALL_FACES = 0x3F;
    /** Each face of a box by its corners ({@link #corners}; x, y and z of a corner up by its bits 1, 2 and 4), in {@link #FACE_SHADE}'s order. */
    private static final int[] FACES = {
            0, 2, 3, 1,
            4, 5, 7, 6,
            0, 4, 6, 2,
            1, 3, 7, 5,
            2, 6, 7, 3,
            0, 1, 5, 4,
    };
    private static final float[] corners = new float[8 * 3];

    /**
     * Which of a box's two sides across one of its axes the eye can see: bit 0 the lower one, bit 1 the upper one. {@code along}
     * is how far the box lies along the half axis, {@code square} the half axis squared.
     */
    private static int sides(float along, float square, float slack) {
        float near = square - slack * (float) Math.sqrt(square);
        return (near < along ? 1 : 0) | (near < -along ? 2 : 0);
    }

    // --- The kinds -------------------------------------------------------------------------------------------------------

    private static int colour(Decor.Piece layer, int i) {
        int[] colours = layer.colors();
        return Decor.PALETTE[colours[Math.floorMod(i, colours.length)]];
    }

    private static void drawTinsel(TreeMotion motion, Matrix4f pose, int light, List<Path> paths, Decor.Piece layer, float grown, float time) {
        float width = 0.9F + layer.amount() * 0.45F;
        tinselLayer = layer;
        tinselTime = time;
        for (Path path : paths) {
            int count = sample(path, motion, grown);
            ribbon(pose, count, 3, width, 0.0F, 1.4F / TEX, 0.0F, 8.0F / TEX, light, TINSEL);
        }
    }

    private static void drawBeads(TreeMotion motion, Matrix4f pose, int light, List<Path> paths, Decor.Piece layer, float grown) {
        float size = 0.5F + layer.amount() * 0.13F;
        // A string of beads, nearly touching: a chain, never a dotted line (spaced out they read as unlit bulbs).
        float gap = size * 1.25F;
        float r = size / 2.0F;
        float in = r * 0.68F;
        float mid = r * 0.72F;
        boolean round = size * sharp >= ROUND_BEAD;
        float plain = r * 0.86F;
        int index = 0;
        for (Path path : paths) {
            int count = sample(path, motion, grown);
            index = along(count, gap, gap * 0.5F, index, (x, y, z, i) -> {
                // A ball: three boxes crossed along the three axes, each a little thinner the other two ways, so no two
                // faces lie in one plane and the outline is round from every side.
                int rgb = colour(layer, i);
                if (!round) {
                    box(pose, x, y, z, plain, plain, plain, 4, 8, 8, 12, rgb, 1.0F, light, true);
                    return;
                }
                box(pose, x, y, z, r, mid, in, 4, 8, 8, 12, rgb, 1.0F, light, true);
                box(pose, x, y, z, in, r, mid, 4, 8, 8, 12, rgb, 1.0F, light, true);
                box(pose, x, y, z, mid, in, r, 4, 8, 8, 12, rgb, 1.0F, light, true);
            });
        }
    }

    /** What is set along a sampled line: number {@code i}, at a point of it. */
    private interface Placer {
        void place(float x, float y, float z, int i);
    }

    /** Calls {@code placer} every {@code gap} pixels along the samples, from {@code first}; returns the next number. */
    private static int along(int count, float gap, float first, int index, Placer placer) {
        if (count < 2) {
            return index;
        }
        float next = first;
        int i = 0;
        while (true) {
            while (i + 1 < count && arcs[i + 1] < next) {
                i++;
            }
            if (i + 1 >= count) {
                return index;
            }
            float span = arcs[i + 1] - arcs[i];
            float s = span < 1.0E-5F ? 0.0F : (next - arcs[i]) / span;
            placer.place(samples[i * 3] + (samples[(i + 1) * 3] - samples[i * 3]) * s,
                    samples[i * 3 + 1] + (samples[(i + 1) * 3 + 1] - samples[i * 3 + 1]) * s,
                    samples[i * 3 + 2] + (samples[(i + 1) * 3 + 2] - samples[i * 3 + 2]) * s, index++);
            next += gap;
        }
    }

    private static void drawRain(TreeMotion motion, Matrix4f pose, int light, List<Strand> rain, Decor.Piece layer, float grown, float time) {
        float wind = motion.weather.wind;
        float half = 0.055F;
        boolean curled = sharp >= COARSE;
        float stand = motion.pose.model().size().stand();
        List<FirModel.Bone> bones = motion.pose.model().bones();
        for (Strand strand : rain) {
            motion.pose.matrix(bones.get(strand.top().bone())).transformPosition(a.set(strand.top().local()));
            // Never down to the stand: the lowest limbs keep their rain short.
            float length = Math.min(strand.length(), a.y - stand) * grown;
            if (length < 0.3F) {
                continue;
            }
            float sway = (0.25F + wind * 0.9F) * (float) Math.sin(time * 1.4F + strand.phase());
            float swayZ = (0.2F + wind * 0.6F) * (float) Math.cos(time * 1.1F + strand.phase() * 1.3F);
            b.set(a.x + sway * length * 0.18F, Math.max(2.5F, a.y - length), a.z + swayZ * length * 0.18F);
            // A strand curls a little away from the trunk on its way down, as tinsel does under its own weight.
            float out = (float) Math.sqrt(a.x * a.x + a.z * a.z);
            float curl = out < 0.01F ? 0.0F : length * 0.07F / out;
            float mx = (a.x + b.x) * 0.5F + a.x * curl;
            float my = (a.y + b.y) * 0.5F;
            float mz = (a.z + b.z) * 0.5F + a.z * curl;
            int rgb = colour(layer, strand.color());
            // It glints as it turns: its brightness wanders, and now and then a strand catches the light and flashes.
            float shimmer = 0.95F + 0.15F * (float) Math.sin(time * 4.0F + strand.phase() * 3.0F);
            boolean flash = Math.sin(time * 2.3F + strand.phase() * 7.0F) > 0.96;
            int lit = flash ? LightTexture.FULL_BRIGHT : light;
            float bright = flash ? 1.25F : shimmer;
            float vt = 8.0F / TEX;
            float vm = (8.0F + Math.min(8.0F, length * 0.65F)) / TEX;
            float vb = (8.0F + Math.min(16.0F, length * 1.3F)) / TEX;
            int shade = QuadBatch.colour(rgb, bright);
            for (int plane = 0; plane < 2; plane++) {
                float ox = plane == 0 ? half : 0.0F;
                float oz = plane == 0 ? 0.0F : half;
                vertex(pose, a.x - ox, a.y, a.z - oz, shade, 0.0F, vt, lit);
                vertex(pose, a.x + ox, a.y, a.z + oz, shade, 1.0F / TEX, vt, lit);
                if (curled) {
                    vertex(pose, mx + ox, my, mz + oz, shade, 1.0F / TEX, vm, lit);
                    vertex(pose, mx - ox, my, mz - oz, shade, 0.0F, vm, lit);
                    vertex(pose, mx - ox, my, mz - oz, shade, 0.0F, vm, lit);
                    vertex(pose, mx + ox, my, mz + oz, shade, 1.0F / TEX, vm, lit);
                }
                vertex(pose, b.x + ox, b.y, b.z + oz, shade, 1.0F / TEX, vb, lit);
                vertex(pose, b.x - ox, b.y, b.z - oz, shade, 0.0F, vb, lit);
            }
        }
    }

    private static void drawSnow(TreeMotion motion, List<Snow> snows, float grown) {
        // Snow lies on the needles themselves: a snowy bone is drawn from the copy of its sprays with snow painted on their
        // tops (FirRenderer.drawTree, from the next frame), so it follows every limb and its motion. Put on, it settles from
        // the top down in patches; taken off, it goes from the foot up.
        List<FirModel.Bone> bones = motion.pose.model().bones();
        float tall = motion.pose.model().size().pixels();
        for (Snow snow : snows) {
            if (grown < 1.0F) {
                motion.pose.matrix(bones.get(snow.bone())).transformPosition(a.set(snow.x(), snow.y(), 0.0F));
                float fromTop = Math.max(0.0F, Math.min(1.0F, 1.0F - a.y / tall));
                // Shifted by the bone's own number, so it settles in patches, never as a line moving down.
                float settle = 0.8F * fromTop + 0.2F * ((snow.bone() * 0x9E3779B1) >>> 24) / 255.0F;
                if (settle >= grown) {
                    continue;
                }
            }
            motion.snowy.set(snow.bone());
        }
    }

    private static void drawLights(TreeMotion motion, MultiBufferSource buffers, Matrix4f pose, int light, List<Path> paths, List<Anchor> tips,
            Decor.Piece layer, float grown, float time, float glows) {
        float gap = LIGHT_GAPS[layer.amount() - 1];
        float size = switch (layer.shape()) {
            case Decor.CONE -> 0.42F;
            case Decor.TINY -> 0.26F;
            default -> 0.48F;
        };
        float tall = layer.shape() == Decor.CONE ? size * 1.8F : size;
        bulbCount = 0;
        int index = 0;
        for (Path path : paths) {
            int count = sample(path, motion, grown);
            if (sharp >= FirRenderer.THIN) {
                ribbon(pose, count, 2, 0.22F, 12.5F / TEX, 0.0F, 8.5F / TEX, 8.5F / TEX, light, (i, k) -> WIRE);
            }
            index = along(count, gap, gap * 0.5F, index, (x, y, z, i) -> addBulb(x, y - tall * 0.8F, z, i));
        }
        if (!tips.isEmpty()) {
            List<FirModel.Bone> bones = motion.pose.model().bones();
            int shown = (int) Math.ceil(tips.size() * grown);
            for (int i = 0; i < shown; i++) {
                Anchor anchor = tips.get(i);
                motion.pose.matrix(bones.get(anchor.bone())).transformPosition(a.set(anchor.local()));
                addBulb(a.x, a.y, a.z, i);
            }
        }
        if (bulbCount > 0 && !motion.sparkleReady) {
            int n = motion.random.nextInt(bulbCount);
            motion.sparkle.set(bulbs[n * 4], bulbs[n * 4 + 1], bulbs[n * 4 + 2]);
            motion.sparkleReady = true;
        }
        // A star just set on the top sends a wave of light down the string.
        float front = Float.NaN;
        if (motion.pulseAt >= 0.0F) {
            float since = time - motion.pulseAt;
            if (since > 1.6F) {
                motion.pulseAt = -1.0F;
            } else {
                float top = motion.pose.model().size().pixels() - 1.0F;
                front = top - since * top * 32.0F / 47.0F;
            }
        }
        if (pack) {
            // Under a shader pack the sockets stay on the wire, the bulbs go where the pack lights them as lights: drawn as a
            // beacon's beam is, solid, with no soft glow of the tree's own (FirRenderTypes). The caller ends the batch.
            drawBulbs(pose, light, layer, size, tall, time, front, false);
            QuadBatch.end();
            QuadBatch.anyFormat(buffers.getBuffer(RenderType.beaconBeam(TEXTURE, false)));
            drawBulbs(pose, light, layer, size, tall, time, front, true);
            return;
        }
        drawBulbs(pose, light, layer, size, tall, time, front, true);
        drawBulbs(pose, light, layer, size, tall, time, front, false);
        QuadBatch.end();
        QuadBatch.glow(buffers.getBuffer(FirRenderTypes.GLOW_BOTH));
        float radius = (layer.shape() == Decor.TINY ? 2.0F : 3.2F) * (0.7F + 0.3F * glows);
        for (int n = 0; n < bulbCount; n++) {
            int i = (int) bulbs[n * 4 + 3];
            float on = lit(layer.mode(), i, time, bulbs[n * 4 + 1], front);
            if (on > 0.05F) {
                // Well in front of the bulb: the needles round it would cut a glow drawn at its middle to a few specks.
                disc(pose, bulbs[n * 4] - toward.x * 2.4F, bulbs[n * 4 + 1] - toward.y * 2.4F, bulbs[n * 4 + 2] - toward.z * 2.4F,
                        radius * (0.8F + 0.2F * on), colour(layer, i), 0.7F * on * glows);
            }
        }
    }

    /**
     * The frame's bulbs ({@code glass} true: each bulb and its white-hot core) or their sockets ({@code glass} false). Under a
     * shader pack the bulbs take the fully opaque middle of their picture: a beacon's beam is drawn with no cut-out, so the
     * clear corners would show black.
     */
    private static void drawBulbs(Matrix4f pose, int light, Decor.Piece layer, float size, float tall, float time, float front,
            boolean glass) {
        int u0 = pack ? 9 : 8;
        int u1 = pack ? 11 : 12;
        for (int n = 0; n < bulbCount; n++) {
            float x = bulbs[n * 4];
            float y = bulbs[n * 4 + 1];
            float z = bulbs[n * 4 + 2];
            int i = (int) bulbs[n * 4 + 3];
            if (!glass) {
                if (layer.shape() != Decor.TINY && sharp >= SOCKETS) {
                    // The dark socket the bulb sits in, on the wire: what makes a string of lights read as one from close by.
                    float cap = size * 0.34F;
                    box(pose, x, y + tall + cap * 0.7F, z, size * 0.62F, cap, size * 0.62F, 12, 9, 14, 11, SOCKET, 1.0F, light, true);
                }
                continue;
            }
            float on = lit(layer.mode(), i, time, y, front);
            int rgb = pack ? richer(colour(layer, i), PACK_SATURATION) : colour(layer, i);
            float bright = 0.35F + 0.75F * on;
            float middle = y;
            if (layer.shape() == Decor.CONE) {
                // A cone bulb narrows to its tip: a wide upper part and a narrow one under it.
                box(pose, x, y + tall * 0.4F, z, size, tall * 0.6F, size, u0, u0, u1, u1, rgb, bright, LightTexture.FULL_BRIGHT, false);
                box(pose, x, y - tall * 0.6F, z, size * 0.58F, tall * 0.4F, size * 0.58F, u0, pack ? u0 : 9, u1, u1, rgb, bright,
                        LightTexture.FULL_BRIGHT, false);
                middle = y + tall * 0.25F;
            } else {
                box(pose, x, y, z, size, tall, size, u0, u0, u1, u1, rgb, bright, LightTexture.FULL_BRIGHT, false);
            }
            if (on > 0.4F && sharp >= FirRenderer.THIN) {
                // A white-hot core on the side towards the viewer: the bulb reads as lit even by day, without its glow. Under a
                // shader pack a pale tint of the bulb's colour: packs make white shine far more than a colour (Photon by its
                // lightness), and a white core's bloom washed the colour out of the bulb.
                float core = size * 0.38F;
                float in = size * 0.75F;
                box(pose, x - toward.x * in, middle - toward.y * in, z - toward.z * in, core, core, core, 9, 9, 11, 11,
                        pack ? paler(rgb, CORE_WHITE) : 0xFFFFFF, on, LightTexture.FULL_BRIGHT, false);
            }
        }
    }

    /** {@code rgb} with its saturation times {@code times}, the same hue and brightest channel. */
    private static int richer(int rgb, float times) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        int top = Math.max(r, Math.max(g, b));
        r = Math.max(0, Math.round(top - (top - r) * times));
        g = Math.max(0, Math.round(top - (top - g) * times));
        b = Math.max(0, Math.round(top - (top - b) * times));
        return r << 16 | g << 8 | b;
    }

    /** {@code rgb} moved {@code white} of the way to white. */
    private static int paler(int rgb, float white) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        return Math.round(r + (255 - r) * white) << 16 | Math.round(g + (255 - g) * white) << 8 | Math.round(b + (255 - b) * white);
    }

    /** A bulb's brightness by the mode, raised where the star's wave of light passes ({@code front}, NaN for none). */
    private static float lit(int mode, int i, float time, float y, float front) {
        float on = brightness(mode, i, time);
        if (front == front) {
            float d = (y - front) / 5.0F;
            on = Math.min(1.0F, on + (float) Math.exp(-d * d));
        }
        return on;
    }

    private static void addBulb(float x, float y, float z, int i) {
        if ((bulbCount + 1) * 4 > bulbs.length) {
            bulbs = java.util.Arrays.copyOf(bulbs, bulbs.length * 2);
        }
        bulbs[bulbCount * 4] = x;
        bulbs[bulbCount * 4 + 1] = y;
        bulbs[bulbCount * 4 + 2] = z;
        bulbs[bulbCount * 4 + 3] = i;
        bulbCount++;
    }

    /** How bright bulb {@code i} is now, 0 to 1, by the lights' mode. */
    static float brightness(int mode, int i, float time) {
        float phase = (i * 0.618034F) % 1.0F * 6.2832F;
        return switch (mode) {
            case Decor.TWINKLE -> {
                float wave = 0.5F + 0.5F * (float) Math.sin(time * (1.3F + (i % 5) * 0.27F) + phase);
                yield 0.45F + 0.55F * wave * wave;
            }
            case Decor.CHASE -> {
                float wave = (float) Math.sin((i / 5.0F - time * 1.1F) * 6.2832F);
                yield 0.18F + 0.82F * Math.max(0.0F, wave) * Math.max(0.0F, wave);
            }
            case Decor.BREATHE -> 0.3F + 0.7F * (0.5F + 0.5F * (float) Math.sin(time * 1.6F));
            case Decor.ALTERNATE -> (i + (int) (time / 0.75F)) % 2 == 0 ? 1.0F : 0.15F;
            default -> 1.0F;
        };
    }

    /** A soft round glow turned to the camera, in the model's space. */
    private static void disc(Matrix4f pose, float x, float y, float z, float radius, int rgb, float alpha) {
        int middle = QuadBatch.glowColour(rgb, alpha);
        int none = QuadBatch.glowColour(rgb, 0.0F);
        // In slices two segments wide: a quad for each two.
        for (int s = 0; s < GLOW_SEGMENTS; s += 2) {
            glow(pose, x, y, z, 0.0F, 0.0F, middle);
            glow(pose, x, y, z, GLOW_COS[s + 2] * radius, GLOW_SIN[s + 2] * radius, none);
            glow(pose, x, y, z, GLOW_COS[s + 1] * radius, GLOW_SIN[s + 1] * radius, none);
            glow(pose, x, y, z, GLOW_COS[s] * radius, GLOW_SIN[s] * radius, none);
        }
    }

    private static void glow(Matrix4f pose, float x, float y, float z, float across, float upward, int colour) {
        pose.transformPosition(point.set(x + right.x * across + up.x * upward, y + right.y * across + up.y * upward,
                z + right.z * across + up.z * upward));
        QuadBatch.glowVertex(point.x, point.y, point.z, colour);
    }
}
