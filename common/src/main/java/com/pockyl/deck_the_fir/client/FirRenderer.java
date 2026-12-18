package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.mixin.GameRendererAccessor;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeBlock;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.deck_the_fir.tree.OrnamentKind;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.SceneBuffers;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws a standing fir from its model, every bone where the tree's motion holds it, and each ornament hanging on a short
 * thread under its hook: an item flat, a block as a small cube, a light at full brightness.
 */
public final class FirRenderer implements BlockEntityRenderer<FirTreeBlockEntity, FirRenderer.State> {
    private static final Identifier TEXTURE = DeckTheFir.id("textures/entity/fir_tree.png");
    private static final float SNOW_V = FirModel.SNOW_ROWS / 64.0F;
    /** A soft round glow, drawn added onto what is behind it and never hiding anything. */
    /** Segments of a round glow, and their corners. */
    private static final int DISC = 10;
    private static final float[] DISC_COS = new float[DISC + 1];
    private static final float[] DISC_SIN = new float[DISC + 1];

    static {
        for (int i = 0; i <= DISC; i++) {
            DISC_COS[i] = (float) Math.cos(Math.PI * 2.0 * i / DISC);
            DISC_SIN[i] = (float) Math.sin(Math.PI * 2.0 * i / DISC);
        }
    }

    /** The warm colour of the twinkle on a free hook. */
    private static final int GLINT = 0xFFDC80;
    /** A pure white texel of {@link DecorDraw#TEXTURE}, for shapes coloured by their vertices only. */
    private static final float WHITE_U = 9.5F / 32.0F;
    private static final float WHITE_V = 9.5F / 32.0F;
    /** The glint's rays and core (model pixels): a small soft spark that marks the hook without hiding the needles round it. */
    private static final float GLINT_RAY = 2.0F;
    private static final float GLINT_DISC = 0.9F;
    /** An ornament clicked onto a hook and on its way there in the model's hand: drawn see-through on its branch. */
    private static final int AWAITED = 0x70FFFFFF;
    /** The gold of the threads: the middle of a one-colour texture of their own. */
    private static final Identifier THREAD_TEXTURE = DeckTheFir.id("textures/entity/fir_thread.png");
    /** Thread length and width, model pixels: a thing hangs just under its twig. */
    private static final float THREAD = 1.0F;
    private static final float THREAD_WIDTH = 0.2F;
    /** Ornament sizes, blocks: a flat item across, a block's edge. */
    private static final float ITEM_SIZE = 0.25F;
    private static final float BLOCK_SIZE = 0.155F;
    /** Blocks from the camera past which a tree goes without its twigs, fill sprigs, beads and rain. */
    private static final double DETAIL = 48.0;
    /** Blocks past which a tree's shadow goes without its twigs, fill sprigs and ornaments: they are smaller than a dot of it. */
    private static final double SHADOW_DETAIL = 32.0;
    /** Under this many screen pixels to a model pixel the threads, the wires and the cores of the bulbs are too thin to show. */
    static final float THIN = 1.0F;
    /**
     * How far past edge on (the cosine of it) a side must be turned from the eye to be left out: the view bobs and shakes a
     * little after that is decided.
     */
    static final float EDGE_ON = 0.06F;
    private static final int WHITE = QuadBatch.colour(0xFFFFFF, 1.0F);

    private final ItemModelResolver items;
    private final Matrix4f combined = new Matrix4f();
    private final Matrix3f normals = new Matrix3f();
    private final Matrix3f boneNormals = new Matrix3f();
    private final Vector3f point = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private final Vector3f hook = new Vector3f();
    /** The packed light of the tree's blocks, bottom to top; over the top of a shorter tree that of its top block. */
    private final int[] parts = new int[FirSize.MOST];
    /** How large a star on the top of the tree being drawn is, of what it is on a medium tree. */
    private float topperSize = 1.0F;
    /** The turn that shows a star on the top to the camera, model degrees, for the tree being drawn. */
    private float topperTurn;
    /**
     * A star on the top sways slowly to each side of the camera, degrees and radians a second: its facets catch the light
     * and its thickness shows, and it is never seen edge on.
     */
    private static final float TOPPER_SWAY = 28.0F;
    private static final float TOPPER_SWAY_SPEED = 0.7F;
    /** How far a star on the top slides down over the tip, model pixels, and how much larger it is than a hung thing. */
    private static final float TOPPER_SINK = 1.0F;
    private static final float TOPPER_SIZE = 1.9F;
    /** How long the measure of a hung thing's model is kept, seconds: a resource pack or the thing itself can change it. */
    private static final float MEASURED = 2.0F;
    /** Thicker than a flat item's sheet (a sixteenth, drawn a little larger by some mods): a model with a body of its own. */
    private static final double FLAT = 0.1;
    /** The measures of what hangs on the trees in view; see {@link #shape}. */
    private final Map<ItemStack, Shape> shapes = new WeakHashMap<>();

    /** What a hung thing's model is like as the fixed display draws it: its lowest and highest point, with a body or flat. */
    private record Shape(float low, float high, boolean block, long until) {
    }

    /** A tree in view: gathered and drawn on the same thread, it draws from the tree itself. */
    public static final class State extends BlockEntityRenderState {
        @Nullable
        private FirTreeBlockEntity tree;
    }

    /** The dressing bauble's hanging point over its middle, model pixels: it is drawn hanging by its loop under that point. */
    private static final float DRESS_HANG = 3.0F;

    public FirRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FirTreeBlockEntity tree, State state, float partialTick, Vec3 cameraPosition,
            @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tree, state, partialTick, cameraPosition, breakProgress);
        state.tree = tree;
    }

    @Override
    public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState cameraState) {
        FirTreeBlockEntity tree = state.tree;
        if (tree == null || tree.getLevel() == null) {
            return;
        }
        int light = state.lightCoords;
        SubmittedBuffers buffers = new SubmittedBuffers();
        BlockPos pos = tree.getBlockPos();
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        int blocks = tree.size().blocks;
        // Drawn off screen too (it is several blocks tall), so a tree out of the view is left out here.
        if (!inView(camera, pos, blocks)) {
            return;
        }
        TreeMotion motion = TreeMotion.of(tree);
        boolean shadow = ShaderPass.shadow();
        QuadBatch.view(cameraState, poses.last().pose(), pos);
        double distance = camera.position().distanceToSqr(pos.getX() + 0.5, pos.getY() + blocks / 2.0, pos.getZ() + 0.5);
        boolean near = distance < TreeMotion.NEAR * TreeMotion.NEAR;
        double detailed = shadow ? SHADOW_DETAIL : DETAIL;
        boolean detail = distance < detailed * detailed;
        motion.close = distance < 24.0 * 24.0;
        Vector3f toCamera = new Vector3f((float) (camera.position().x - pos.getX() - 0.5), 0.0F, (float) (camera.position().z - pos.getZ() - 0.5))
                .rotateY((float) Math.toRadians(-TreeMotion.turn(tree.getBlockState().getValue(FirTreeBlock.FACING))));
        topperSize = tree.size().topper();
        topperTurn = (float) Math.toDegrees(Math.atan2(toCamera.x, toCamera.z)) + TOPPER_SWAY * (float) Math.sin(motion.time * TOPPER_SWAY_SPEED);
        // The shadow map shows the tree as the frame drew it last: it moves on once a frame.
        if (!shadow || motion.time == 0.0F) {
            motion.update(tree, near);
        }
        Level level = tree.getLevel();
        parts[0] = light;
        for (int up = 1; up < parts.length; up++) {
            parts[up] = up < blocks ? LevelRenderer.getLightColor(level, pos.above(up)) : parts[up - 1];
        }
        // Glows are for the dark: by day they only tint, at night they shine.
        float dark = 1.0F - (1.0F - level.getSkyDarken() / 11.0F) * (LightTexture.sky(light) / 15.0F);
        float glows = 0.25F + 0.75F * Math.max(0.0F, Math.min(1.0F, dark));
        Direction facing = tree.getBlockState().getValue(FirTreeBlock.FACING);
        poses.pushPose();
        poses.translate(0.5F, 0.0F, 0.5F);
        poses.mulPose(Axis.YP.rotationDegrees(TreeMotion.turn(facing)));
        float pixel = motion.grown() / 16.0F;
        poses.scale(pixel, pixel, pixel);
        // The needles are most of what is drawn, so they go straight to the game; the rest is kept in the buffers till the end.
        int[] lit = parts.clone();
        boolean fromEye = QuadBatch.fromEye();
        collector.submitCustomGeometry(poses, RenderTypes.entityCutout(TEXTURE), (pose, consumer) -> {
            System.arraycopy(lit, 0, parts, 0, parts.length);
            drawTree(motion, pose, consumer, detail, fromEye);
        });
        if (shadow && !detail) {
            poses.popPose();
            return;
        }
        Map<String, ItemStack> hung = tree.ornaments().all();
        FirModel model = motion.pose.model();
        if (!shadow) {
            float sharpness = sharpness(Math.sqrt(distance));
            if (sharpness >= THIN) {
                drawThreads(motion, hung, poses, buffers);
            }
            DecorDraw.draw(tree, motion, poses, buffers, parts, glows, detail, sharpness, facing, camera);
        }
        for (Map.Entry<String, ItemStack> entry : hung.entrySet()) {
            FirModel.Hook at = model.hook(entry.getKey());
            if (at != null && shows(motion, at.id())) {
                motion.pose.hook(at, hook);
                boolean pointed = at.id().equals(motion.hovered);
                drawOrnament(level, at.id(), entry.getValue(), poses, collector, pointed ? LightTexture.FULL_BRIGHT : lightAt(hook.y), pointed ? 1.15F : 1.0F, 0.0F,
                        motion.branch(at.id()));
            }
        }
        // Lights glow round about and twinkle, each to its own beat; a star on the top shines. A shader pack makes the glow of
        // what gives light by its own means (FirRenderTypes).
        boolean pack = ShaderPass.inUse();
        for (TreeMotion.Branch branch : motion.branches) {
            if (!shadow && !pack && branch.glow > 0.0F && shows(motion, branch.hook.id()) && hung.containsKey(branch.hook.id())) {
                motion.pose.hook(branch.hook, hook);
                drawLight(level, poses, buffers, facing, camera, branch, motion.time, glows);
            }
        }
        if (motion.dragged != null) {
            hook.set(motion.dragAt);
            drawOrnament(level, motion.dragged, tree.ornaments().get(motion.dragged), poses, collector, LightTexture.FULL_BRIGHT, 1.1F, 0.0F, null);
        }
        for (Map.Entry<String, TreeMotion.Flight> entry : motion.flights.entrySet()) {
            TreeMotion.Flight flight = entry.getValue();
            FirModel.Hook waiting = flight.waits() ? model.hook(entry.getKey()) : null;
            if (waiting != null) {
                // Clicked, and on its way in the model's hand: see-through on its branch until the hand gets there.
                motion.pose.hook(waiting, hook);
                drawOrnament(level, waiting.id(), flight.stack, poses, DiegesisClient.tinted(buffers, AWAITED).submits(), lightAt(hook.y), 1.0F, 0.0F,
                        motion.branch(waiting.id()));
            } else if (!flight.waits() && motion.flightAt(entry.getKey(), flight, hook) != null) {
                float t = flight.progress(motion.time);
                // A thing flying off shrinks as it goes into its player's hands; one flying on turns into its own place.
                float size = flight.landing ? 1.0F : 1.0F - 0.5F * t;
                float spin = (1.0F - t) * 200.0F;
                drawOrnament(level, flight.landing ? entry.getKey() : "off", flight.stack, poses, collector, lightAt(hook.y), size, spin, null);
            }
        }
        if (motion.dressAt != null && !shadow) {
            drawDressBauble(level, tree, motion, poses, buffers, collector, facing);
        }
        if (motion.hovered != null && !shadow) {
            FirModel.Hook at = model.hook(motion.hovered);
            if (at != null && !hung.containsKey(at.id()) && !motion.flights.containsKey(at.id())) {
                motion.pose.hook(at, hook);
                drawGlint(poses, buffers, facing, motion.time);
                if (!motion.preview.isEmpty() && motion.previewSolid) {
                    // Out of the fist onto the hook, as it will hang: on its thread, swinging with the branch, lit.
                    QuadBatch.model(buffers.getBuffer(RenderTypes.entityCutout(THREAD_TEXTURE)));
                    drawThread(poses, motion.pose.hook(at, hook), motion.branch(at.id()), LightTexture.FULL_BRIGHT);
                    QuadBatch.end();
                    motion.pose.hook(at, hook);
                    drawOrnament(level, at.id(), motion.preview, poses, collector, LightTexture.FULL_BRIGHT, 1.0F, 0.0F,
                            motion.branch(at.id()));
                } else if (!motion.preview.isEmpty()) {
                    SubmitNodeCollector ghost = DiegesisClient.tinted(buffers, 0x80FFFFFF).submits();
                    drawOrnament(level, at.id(), motion.preview, poses, ghost, LightTexture.FULL_BRIGHT, 1.0F, 0.0F, null);
                }
            }
        }
        poses.popPose();
        buffers.submitTo(collector);
    }

    /**
     * Whether the tree can be in the picture: the angle from the view's middle to the tree is inside half the screen's
     * diagonal field of view, widened by what the tree's size covers at its distance.
     */
    private static boolean inView(Camera camera, BlockPos pos, int blocks) {
        // Blocks round the tree's middle that its needles, ornaments and glows can reach.
        double reach = blocks / 2.0 + 1.1;
        double dx = pos.getX() + 0.5 - camera.position().x;
        double dy = pos.getY() + 0.1 + blocks / 2.0 - camera.position().y;
        double dz = pos.getZ() + 0.5 - camera.position().z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < reach * 2.0) {
            return true;
        }
        // From the angles the level is drawn with: Forge's camera-angles event sets those and leaves the look vector behind.
        net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(camera.xRot(), camera.yRot());
        double cos = (dx * look.x + dy * look.y + dz * look.z) / distance;
        Minecraft minecraft = Minecraft.getInstance();
        double aspect = Math.max(1.0, minecraft.getWindow().getWidth() / (double) Math.max(1, minecraft.getWindow().getHeight()));
        // Room for a wider view from sprinting or a potion, and for a zoom mod's narrower one never mattering.
        double halfFov = Math.toRadians(minecraft.options.fov().get() * 1.3 / 2.0);
        double halfDiagonal = Math.atan(Math.tan(Math.min(halfFov, Math.toRadians(85.0))) * Math.sqrt(1.0 + aspect * aspect));
        double size = Math.asin(Math.min(1.0, reach / distance));
        return Math.acos(Math.max(-1.0, Math.min(1.0, cos))) <= halfDiagonal + size;
    }

    /** Screen pixels a model pixel takes {@code distance} blocks from the eye. */
    private static float sharpness(double distance) {
        if (!QuadBatch.fromEye()) {
            return Float.MAX_VALUE;
        }
        Minecraft minecraft = Minecraft.getInstance();
        float fov = ((GameRendererAccessor) minecraft.gameRenderer).deck_the_fir$fov(minecraft.gameRenderer.getMainCamera(),
                minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false), true);
        float scale = minecraft.getWindow().getHeight() / 2.0F / (float) Math.tan(Math.toRadians(fov / 2.0F));
        return scale / 16.0F / (float) Math.max(0.5, distance);
    }

    /** A star on the top stands on the leader's tip, turned to the viewer, instead of hanging on a thread. */
    private static boolean topper(String hook, ItemStack stack) {
        return "top".equals(hook) && OrnamentKind.isStar(stack);
    }

    /** The light at {@code y} model pixels up the tree: the block it is in. */
    private int lightAt(float y) {
        return parts[Math.max(0, Math.min(parts.length - 1, (int) (y / 16.0F)))];
    }

    /** Whether a hung ornament is drawn on its hook: not while it is dragged, flies in, or was just taken. */
    private static boolean shows(TreeMotion motion, String hook) {
        return !hook.equals(motion.dragged) && !motion.hidden.containsKey(hook) && !motion.flights.containsKey(hook);
    }

    /**
     * The dressing box's red bauble for tracked hands (VR): beside the tree, turning slowly and bobbing, larger and lit while a
     * hand is at it, glinting while the tree is bare, as the mouse's bauble at the screen's edge does.
     */
    private void drawDressBauble(Level level, FirTreeBlockEntity tree, TreeMotion motion, PoseStack poses, SceneBuffers buffers,
            SubmitNodeCollector collector, Direction facing) {
        if (com.pockyl.deck_the_fir.registry.ModContent.BAUBLES.size() <= net.minecraft.world.item.DyeColor.RED.getId()) {
            return;
        }
        ItemStack bauble = new ItemStack(com.pockyl.deck_the_fir.registry.ModContent.BAUBLES.get(net.minecraft.world.item.DyeColor.RED.getId()));
        float bob = 0.6F * (float) Math.sin(motion.time * 1.7F);
        hook.set(motion.dressAt).add(0.0F, DRESS_HANG + bob, 0.0F);
        if (tree.decor().isBare() && !motion.dressLit) {
            drawGlint(poses, buffers, facing, motion.time);
        }
        drawOrnament(level, "dress", bauble, poses, collector, LightTexture.FULL_BRIGHT, motion.dressLit ? 1.3F : 1.1F,
                motion.time * 25.0F, null);
    }

    /** A small warm twinkle at the free hook under the cursor, turned to the camera and slowly breathing. */
    private void drawGlint(PoseStack poses, SceneBuffers buffers, Direction facing, float time) {
        poses.pushPose();
        poses.translate(hook.x, hook.y, hook.z);
        faceCamera(poses, facing, Minecraft.getInstance().gameRenderer.getMainCamera());
        // A little towards the camera, so the needles round the hook do not hide it.
        poses.translate(0.0F, 0.0F, -3.0F);
        float pulse = 1.0F + 0.12F * (float) Math.sin(time * 4.0F);
        Matrix4f pose = poses.last().pose();
        float turn = (float) Math.toRadians(time * 25.0F);
        if (ShaderPass.inUse()) {
            sparkle(buffers, pose, turn, pulse);
            poses.popPose();
            return;
        }
        QuadBatch.glow(buffers.getBuffer(FirRenderTypes.GLOW));
        for (int ray = 0; ray < 4; ray++) {
            ray(pose, turn + ray * (float) (Math.PI / 2.0), GLINT_RAY * pulse, 0.4F, GLINT, 0.45F);
        }
        disc(pose, GLINT_DISC * pulse, GLINT, 0.55F);
        QuadBatch.end();
        poses.popPose();
    }

    /**
     * The glow round a light hanging from {@link #hook}: a soft disc turned to the camera, in the light's own colour, breathing
     * to its branch's beat. On the top a star gets rays as well.
     */
    private void drawLight(Level level, PoseStack poses, SceneBuffers buffers, Direction facing, Camera camera, TreeMotion.Branch branch,
            float time, float glows) {
        boolean star = branch.hook.isTop() && OrnamentKind.isStar(branch.stack);
        float twinkle = 0.72F + 0.17F * (float) Math.sin(time * 1.7F + branch.phase) + 0.11F * (float) Math.sin(time * 4.3F + branch.phase * 2.3F);
        boolean topper = topper(branch.hook.id(), branch.stack);
        Shape shape = shape(branch.stack, item(branch.stack, level, 0));
        float pixels = scale(shape.block(), topper) * 16.0F;
        float middle = (shape.low() + shape.high()) / 2.0F;
        // The middle of what hangs there, model pixels under the hook (over it for a star on the top), swung with it.
        float down = topper ? TOPPER_SINK - pixels * (middle - shape.low()) : THREAD + pixels * (shape.high() - middle);
        float sx = (float) Math.sin(Math.toRadians(branch.swingX));
        float sz = (float) Math.sin(Math.toRadians(branch.swingZ));
        poses.pushPose();
        poses.translate(hook.x + sx * down, hook.y - down, hook.z + sz * down);
        faceCamera(poses, facing, camera);
        // A little towards the camera, so the ornament itself does not cut the glow in half.
        poses.translate(0.0F, 0.0F, -2.0F);
        int color = OrnamentGlow.colour(branch.stack);
        float strength = Math.min(1.0F, 0.3F + branch.glow * 0.5F) * twinkle * (star ? Math.max(0.6F, glows) : glows);
        QuadBatch.glow(buffers.getBuffer(FirRenderTypes.GLOW));
        Matrix4f pose = poses.last().pose();
        disc(pose, (star ? 9.0F * topperSize : 4.5F) * (0.92F + 0.08F * twinkle), color, strength * 0.7F);
        if (star) {
            // Eight soft rays, long and short by turns, slowly turning.
            float turn = (float) Math.toRadians(time * 12.0F);
            for (int ray = 0; ray < 8; ray++) {
                float length = (ray % 2 == 0 ? 15.0F : 10.0F) * topperSize * (0.9F + 0.1F * twinkle);
                ray(pose, turn + ray * (float) (Math.PI / 4.0), length, 1.1F, color, strength);
            }
        }
        QuadBatch.end();
        poses.popPose();
    }

    /** A turn for the pose, set anew before each use: the frame loop allocates nothing. Render thread only. */
    private static final Quaternionf TURN = new Quaternionf();

    /** Undoes the tree's turn and turns the pose to the camera: x right, y up, the camera looking along +z. */
    private static void faceCamera(PoseStack poses, Direction facing, Camera camera) {
        float back = (float) Math.toRadians(-TreeMotion.turn(facing));
        // A quaternion turn: GPUBooster's fast math turns a pose's own matrices (rotateY) the wrong way round.
        poses.mulPose(TURN.rotationY(back));
        // From 1.21 the camera's own axes are x right, z to the eye.
        poses.mulPose(camera.rotation());
        poses.mulPose(Axis.YP.rotationDegrees(180.0F));
    }

    /**
     * The glint under a shader pack, which draws no soft glow of ours (FirRenderTypes): four thin rays and a small middle in
     * one colour, drawn as a beacon's beam is, so the pack lights them as a light and blooms them.
     */
    private void sparkle(SceneBuffers buffers, Matrix4f pose, float turn, float pulse) {
        QuadBatch.anyFormat(buffers.getBuffer(RenderTypes.beaconBeam(DecorDraw.TEXTURE, false)));
        QuadBatch.normal(point.set(0.0F, 0.0F, -1.0F));
        int colour = QuadBatch.colour(GLINT, 1.0F);
        float length = GLINT_RAY * pulse;
        for (int ray = 0; ray < 4; ray++) {
            float angle = turn + ray * (float) (Math.PI / 2.0);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            // As ray(): along (cos, sin), across (-sin, cos); thin at the middle, thinner at the tip.
            solidVertex(pose, sin * 0.16F, -cos * 0.16F, colour);
            solidVertex(pose, -sin * 0.16F, cos * 0.16F, colour);
            solidVertex(pose, cos * length - sin * 0.05F, sin * length + cos * 0.05F, colour);
            solidVertex(pose, cos * length + sin * 0.05F, sin * length - cos * 0.05F, colour);
        }
        float radius = GLINT_DISC * pulse * 0.45F;
        for (int i = 0; i < DISC; i += 2) {
            solidVertex(pose, 0.0F, 0.0F, colour);
            solidVertex(pose, radius * DISC_COS[i + 2], radius * DISC_SIN[i + 2], colour);
            solidVertex(pose, radius * DISC_COS[i + 1], radius * DISC_SIN[i + 1], colour);
            solidVertex(pose, radius * DISC_COS[i], radius * DISC_SIN[i], colour);
        }
        QuadBatch.end();
    }

    private void solidVertex(Matrix4f pose, float x, float y, int colour) {
        pose.transformPosition(point.set(x, y, 0.0F));
        QuadBatch.vertex(point.x, point.y, point.z, colour, WHITE_U, WHITE_V, LightTexture.FULL_BRIGHT);
    }

    /*
     * Glows (without a shader pack) are drawn as the game draws lightning: colour by vertex, no texture, the alpha falling to
     * nothing at the edge, added onto what is behind. Quads are wound to face the camera (clockwise seen from +z).
     */

    /** A soft round glow of {@code radius} pixels: bright in the middle, half at 0.4 of the way out, nothing at the edge. */
    private void disc(Matrix4f pose, float radius, int color, float alpha) {
        float inner = radius * 0.4F;
        int middle = QuadBatch.glowColour(color, alpha);
        int half = QuadBatch.glowColour(color, alpha * 0.45F);
        int none = QuadBatch.glowColour(color, 0.0F);
        // The middle in slices two segments wide: a quad for each two.
        for (int i = 0; i < DISC; i += 2) {
            glowVertex(pose, 0.0F, 0.0F, middle);
            glowVertex(pose, inner * DISC_COS[i + 2], inner * DISC_SIN[i + 2], half);
            glowVertex(pose, inner * DISC_COS[i + 1], inner * DISC_SIN[i + 1], half);
            glowVertex(pose, inner * DISC_COS[i], inner * DISC_SIN[i], half);
        }
        for (int i = 0; i < DISC; i++) {
            glowVertex(pose, inner * DISC_COS[i], inner * DISC_SIN[i], half);
            glowVertex(pose, inner * DISC_COS[i + 1], inner * DISC_SIN[i + 1], half);
            glowVertex(pose, radius * DISC_COS[i + 1], radius * DISC_SIN[i + 1], none);
            glowVertex(pose, radius * DISC_COS[i], radius * DISC_SIN[i], none);
        }
    }

    /** A soft ray from the middle out at {@code angle} (radians), {@code width} pixels wide there, fading to its tip. */
    private void ray(Matrix4f pose, float angle, float length, float width, int color, float alpha) {
        int root = QuadBatch.glowColour(color, alpha);
        int none = QuadBatch.glowColour(color, 0.0F);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float w = width / 2.0F;
        float tip = w * 0.3F;
        // Along (cos, sin), across (-sin, cos).
        glowVertex(pose, sin * w, -cos * w, root);
        glowVertex(pose, -sin * w, cos * w, root);
        glowVertex(pose, cos * length - sin * tip, sin * length + cos * tip, none);
        glowVertex(pose, cos * length + sin * tip, sin * length - cos * tip, none);
    }

    private void glowVertex(Matrix4f pose, float x, float y, int colour) {
        pose.transformPosition(point.set(x, y, 0.0F));
        QuadBatch.glowVertex(point.x, point.y, point.z, colour);
    }

    private void drawTree(TreeMotion motion, PoseStack.Pose last, VertexConsumer consumer, boolean detail, boolean fromEye) {
        // Every needle card has two sides: the one turned away from the eye is not worked out at all.
        QuadBatch.model(consumer);
        List<FirModel.Bone> bones = motion.pose.model().bones();
        for (int b = 0; b < bones.size(); b++) {
            FirModel.Bone bone = bones.get(b);
            if (bone.quads.isEmpty() || !detail && bone.detail) {
                continue;
            }
            int light = lightAt(bone.pivot.y);
            // A snowy bone takes the copy of its sprays with snow painted on their tops: on the faces turned up only, so
            // snow is never seen from under a tier.
            float snow = bone.snowable && motion.snowy.get(bone.index) ? SNOW_V : 0.0F;
            Matrix4f matrix = motion.pose.matrix(bone);
            last.pose().mul(matrix, combined);
            last.normal().mul(boneNormals.set(matrix), normals);
            for (int q = 0; q < bone.quads.size(); q++) {
                FirModel.Quad quad = bone.quads.get(q);
                normals.transform(normal.set(quad.normal()));
                float[] p = quad.positions();
                if (fromEye && normal.dot(combined.transformPosition(point.set(p[0], p[1], p[2]))) > EDGE_ON * point.length()) {
                    continue;
                }
                QuadBatch.normal(normal);
                float[] uv = quad.uvs();
                float shift = quad.normal().y() > 0.0F ? snow : 0.0F;
                for (int i = 0; i < 4; i++) {
                    combined.transformPosition(point.set(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]));
                    QuadBatch.vertex(point.x, point.y, point.z, WHITE, uv[i * 2], uv[i * 2 + 1] + shift, light);
                }
            }
        }
        QuadBatch.end();
    }

    private void drawThreads(TreeMotion motion, Map<String, ItemStack> hung, PoseStack poses, SceneBuffers buffers) {
        FirModel model = motion.pose.model();
        QuadBatch.model(buffers.getBuffer(RenderTypes.entityCutout(THREAD_TEXTURE)));
        for (Map.Entry<String, ItemStack> entry : hung.entrySet()) {
            FirModel.Hook at = model.hook(entry.getKey());
            if (at != null && shows(motion, at.id()) && !topper(at.id(), entry.getValue())) {
                drawThread(poses, motion.pose.hook(at, hook), motion.branch(at.id()), lightAt(hook.y));
            }
        }
        if (motion.dragged != null) {
            drawThread(poses, hook.set(motion.dragAt), null, lightAt(hook.y));
        }
        QuadBatch.end();
    }

    /** A thin crossed thread down from the hook, swung with what hangs on it, seen from both sides. */
    private void drawThread(PoseStack poses, Vector3f from, TreeMotion.Branch swing, int light) {
        poses.pushPose();
        poses.translate(from.x, from.y, from.z);
        swing(poses, swing);
        PoseStack.Pose last = poses.last();
        float w = THREAD_WIDTH / 2.0F;
        for (int side = 0; side < 2; side++) {
            float dx = side == 0 ? w : 0.0F;
            float dz = side == 0 ? 0.0F : w;
            for (int face = 0; face < 2; face++) {
                float sign = face == 0 ? 1.0F : -1.0F;
                last.normal().transform(normal.set(side == 0 ? 0.0F : sign, 0.0F, side == 0 ? sign : 0.0F));
                QuadBatch.normal(normal);
                float ex = dx * sign;
                float ez = dz * sign;
                threadVertex(last.pose(), -ex, 0.0F, ez, light);
                threadVertex(last.pose(), -ex, -THREAD, ez, light);
                threadVertex(last.pose(), ex, -THREAD, -ez, light);
                threadVertex(last.pose(), ex, 0.0F, -ez, light);
            }
        }
        poses.popPose();
    }

    /** Turns the pose by the swing of what hangs on {@code branch}, about the hook; nothing for null. */
    private static void swing(PoseStack poses, TreeMotion.Branch branch) {
        if (branch == null || branch.swingX == 0.0F && branch.swingZ == 0.0F) {
            return;
        }
        // Quaternion turns, as in faceCamera: GPUBooster's fast math turns a pose's own matrices the wrong way round.
        poses.mulPose(TURN.rotationZ((float) Math.toRadians(branch.swingX)));
        poses.mulPose(TURN.rotationX((float) Math.toRadians(-branch.swingZ)));
    }

    private void threadVertex(Matrix4f pose, float x, float y, float z, int light) {
        pose.transformPosition(point.set(x, y, z));
        QuadBatch.vertex(point.x, point.y, point.z, WHITE, 0.5F, 0.5F, light);
    }

    /**
     * An ornament hanging from {@link #hook}: turned by its hook's own seed, {@code spin} degrees more while it flies, at
     * {@code size} times its size.
     */
    private void drawOrnament(Level level, String seedOf, ItemStack stack, PoseStack poses, SubmitNodeCollector collector, int light,
            float size, float spin, TreeMotion.Branch swing) {
        if (stack.isEmpty()) {
            return;
        }
        int seed = seedOf.hashCode() * 31 + 17;
        ItemStackRenderState item = item(stack, level, seed);
        Shape shape = shape(stack, item);
        boolean block = shape.block();
        boolean topper = topper(seedOf, stack);
        float scale = scale(block, topper) * size;
        // A flat thing shows its face outwards from the trunk, a little turned by its own seed, never edge on to the viewer.
        float outward = Math.abs(hook.x) + Math.abs(hook.z) < 2.0F ? 180.0F : (float) Math.toDegrees(Math.atan2(hook.x, hook.z));
        float turn = block ? (seed & 0xFFFF) / 65535.0F * 360.0F + spin : outward + ((seed & 0xFFFF) / 65535.0F - 0.5F) * 60.0F + spin;
        float tilt = ((seed >>> 16) & 0xFF) / 255.0F * 16.0F - 8.0F;
        if (topper) {
            turn = topperTurn + spin;
            tilt = 0.0F;
        }
        poses.pushPose();
        poses.translate(hook.x, hook.y, hook.z);
        swing(poses, swing);
        // Hung by its real top (a bauble's loop, a lantern's handle) just under the thread; a star on the top stands on its foot,
        // slid over the tip.
        poses.translate(0.0F, topper ? -TOPPER_SINK : -THREAD, 0.0F);
        poses.scale(16.0F, 16.0F, 16.0F);
        poses.translate(0.0F, -scale * (topper ? shape.low() : shape.high()), 0.0F);
        poses.mulPose(Axis.YP.rotationDegrees(turn));
        poses.mulPose(Axis.ZP.rotationDegrees(tilt));
        poses.scale(scale, scale, scale);
        int glow = OrnamentKind.glows(stack) ? LightTexture.FULL_BRIGHT : light;
        item.submit(poses, collector, glow, OverlayTexture.NO_OVERLAY, 0);
        poses.popPose();
    }

    /** Blocks a unit of the fixed display takes on the tree: a flat item, a block (drawn at half size), a star on the top. */
    private float scale(boolean block, boolean topper) {
        return (block ? BLOCK_SIZE * 2.0F : ITEM_SIZE) * (topper ? TOPPER_SIZE * topperSize : 1.0F);
    }

    /** A stack as its fixed display draws it. */
    private ItemStackRenderState item(ItemStack stack, Level level, int seed) {
        ItemStackRenderState item = new ItemStackRenderState();
        items.updateForTopItem(item, stack, ItemDisplayContext.FIXED, level, null, seed);
        return item;
    }

    /**
     * The lowest and highest point of an item's model as its fixed display draws it, in display units with the model's middle
     * at 0, and whether it has a body of its own. Measured now and then, not every frame.
     */
    private Shape shape(ItemStack stack, ItemStackRenderState item) {
        long now = System.nanoTime();
        Shape known = shapes.get(stack);
        if (known != null && known.until() - now > 0L) {
            return known;
        }
        float low = -0.5F;
        float high = 0.5F;
        boolean block = true;
        if (!item.isEmpty()) {
            AABB box = item.getModelBoundingBox();
            if (box.maxY > box.minY) {
                low = (float) box.minY;
                high = (float) box.maxY;
                block = item.usesBlockLight() || box.getZsize() > FLAT;
            }
        }
        Shape shape = new Shape(low, high, block, now + (long) (MEASURED * 1.0E9F));
        shapes.put(stack, shape);
        return shape;
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** Culls by the tree's own box on NeoForge; Fabric never culls this renderer by one. */
    public AABB getRenderBoundingBox(FirTreeBlockEntity tree) {
        return tree.getRenderBoundingBox();
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
