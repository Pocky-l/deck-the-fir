package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.client.NodeView;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The local player decorating a tree. Each hook is a node of the scene that rides on its branch; the hooks on the far side
 * of the trunk are switched off, so a press there turns the tree instead.
 *
 * <ul>
 *   <li>A press on a free hook hangs one of what the player holds (the cursor's stack, else the hand's); held down and swept
 *   over the tree, it hangs one on each free hook passed.</li>
 *   <li>A press on an ornament with nothing to hang takes it back; dragged, it goes along to the free hook it is let go
 *   over. With something to hang, a press on an ornament swaps the two.</li>
 *   <li>A sweep from a free hook with nothing to hang, or one with Shift down, takes back every ornament passed.</li>
 * </ul>
 */
final class Decorating implements StationBehavior {
    /** How far off a hook's line of sight (radians) a sweep still finds it. */
    private static final float SWEEP_REACH = 0.075F;
    /** How far (radians) the cursor must leave a pressed ornament before it is dragged instead of taken. */
    private static final float DRAG_START = 0.05F;
    /** Model pixels from a hook down to the middle of what hangs on it, where a sweep aims for a taken hook. */
    private static final float HANGING_MIDDLE = 5.0F;

    private enum Mode { NONE, HANG, TAKE, PRESSED, DRAG }

    private final StationView view;
    private final FirModel model = FirModel.get();
    private final NodeView[] nodes;
    private final boolean[] front;
    private final ItemStack[] tooltips;
    private Mode mode = Mode.NONE;
    private String pressed;
    /** Hooks this sweep already worked on. */
    private final Set<String> swept = new HashSet<>();
    /** How many more this sweep may hang, as far as the client knows. */
    private int left;
    /**
     * A sweep with a stack on the cursor. The library sends no strokes then (the press is offered to {@link #onItemClick}), so
     * the frame follows the held button and the cursor itself.
     */
    private boolean carriedSweep;
    /** The camera, in scene pixels, and the station's axes in the world, set each frame. */
    private final Vector3f eye = new Vector3f();
    private final Matrix3f toScene = new Matrix3f();
    private Vec3 origin = Vec3.ZERO;
    private final Vector3f scratch = new Vector3f();

    Decorating(StationView view) {
        this.view = view;
        List<FirModel.Hook> hooks = model.hooks();
        nodes = new NodeView[hooks.size()];
        front = new boolean[hooks.size()];
        tooltips = new ItemStack[hooks.size()];
        // Every node starts switched on.
        java.util.Arrays.fill(front, true);
    }

    private FirTreeBlockEntity tree() {
        return view.level() != null && view.level().getBlockEntity(view.pos()) instanceof FirTreeBlockEntity tree ? tree : null;
    }

    @Override
    public void onSceneReady(StationView view) {
        List<FirModel.Hook> hooks = model.hooks();
        for (int i = 0; i < hooks.size(); i++) {
            nodes[i] = view.node(FirScene.NODE + hooks.get(i).id()).orElse(null);
        }
    }

    @Override
    public void onClose(StationView view) {
        FirTreeBlockEntity tree = tree();
        if (tree != null) {
            TreeMotion motion = TreeMotion.of(tree);
            motion.hovered = null;
            motion.preview = ItemStack.EMPTY;
            motion.dragged = null;
        }
        mode = Mode.NONE;
        carriedSweep = false;
        swept.clear();
    }

    // --- Every frame: hooks ride their branches ----------------------------------------------------------------------

    @Override
    public void frame(StationView view, float deltaSeconds) {
        FirTreeBlockEntity tree = tree();
        if (tree == null || !view.isFocused()) {
            return;
        }
        TreeMotion motion = TreeMotion.of(tree);
        locateCamera();
        List<FirModel.Hook> hooks = model.hooks();
        Vector3f at = scratch;
        for (int i = 0; i < hooks.size(); i++) {
            NodeView node = nodes[i];
            if (node == null) {
                continue;
            }
            FirModel.Hook hook = hooks.get(i);
            motion.pose.hook(hook, at);
            // moveTo is by how far from the node's place, which is the hook at rest.
            Vector3fc rest = hook.position();
            node.moveTo(at.x - rest.x(), at.y - rest.y(), at.z - rest.z(), 0.0F);
            // Only the half of the tree that faces the camera: a hook behind the trunk would be hung on through the needles.
            float dx = at.x + FirScene.CENTRE - CENTRE_X;
            float dz = at.z + FirScene.CENTRE - CENTRE_Z;
            boolean faces = hook.isTop() || dx * (eye.x - CENTRE_X) + dz * (eye.z - CENTRE_Z) > -4.0F;
            if (faces != front[i]) {
                node.setEnabled(faces);
                front[i] = faces;
            }
            ItemStack hanging = tree.ornaments().get(hook.id());
            if (tooltips[i] != hanging) {
                tooltips[i] = hanging;
                if (hanging.isEmpty()) {
                    node.setTooltip(null);
                } else {
                    node.setTooltipItem(hanging);
                }
            }
        }
        ItemStack carried = carried();
        if (carriedSweep) {
            sweepCarried(tree, motion, carried);
        } else if (!carried.isEmpty() && mode == Mode.NONE) {
            // Nodes are not hovered with a stack on the cursor: the free hook under it is found here.
            hovered(tree, motion, cursorPoint().map(point -> pick(tree, motion, point, false)).orElse(null));
        }
        ItemStack selection = selection();
        motion.preview = mode == Mode.NONE && motion.hovered != null && !tree.ornaments().has(motion.hovered) ? selection : ItemStack.EMPTY;
        motion.dragged = mode == Mode.DRAG ? pressed : null;
    }

    private static final float CENTRE_X = FirScene.CENTRE;
    private static final float CENTRE_Z = FirScene.CENTRE;

    /** Finds the station's axes in the world and the camera in scene pixels. */
    private void locateCamera() {
        origin = view.toWorld(0.0F, 0.0F, 0.0F);
        Vec3 x = view.toWorld(1.0F, 0.0F, 0.0F).subtract(origin);
        Vec3 y = view.toWorld(0.0F, 1.0F, 0.0F).subtract(origin);
        Vec3 z = view.toWorld(0.0F, 0.0F, 1.0F).subtract(origin);
        toScene.set((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) z.x, (float) z.y, (float) z.z)
                .invert();
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(origin);
        toScene.transform(eye.set((float) camera.x, (float) camera.y, (float) camera.z));
    }

    // --- The mouse -----------------------------------------------------------------------------------------------------

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        FirTreeBlockEntity tree = tree();
        if (tree == null) {
            return;
        }
        TreeMotion motion = TreeMotion.of(tree);
        if (event instanceof SceneEvent.Hover hover) {
            hovered(tree, motion, hookOf(hover.node()));
        } else if (event instanceof SceneEvent.Stroke stroke && stroke.button() == 0) {
            String hook = hookOf(stroke.node());
            switch (stroke.phase()) {
                case HOVER -> hovered(tree, motion, hook);
                case START -> start(tree, motion, hook);
                case MOVE -> move(tree, motion, stroke.point());
                case END -> end(tree, motion, stroke.point());
            }
        }
    }

    /**
     * A press on a hook with a stack on the cursor, or that stack let go over a hook after it was dragged out of the hotbar:
     * hangs one, or swaps, and goes on as a sweep while the button is held.
     */
    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        FirTreeBlockEntity tree = tree();
        String hook = hookOf(node);
        if (tree == null || hook == null || button != 0 || stack.isEmpty() || mode != Mode.NONE && !carriedSweep) {
            return false;
        }
        TreeMotion motion = TreeMotion.of(tree);
        swept.clear();
        swept.add(hook);
        left = stack.getCount();
        if (tree.ornaments().has(hook) && !motion.hidden.containsKey(hook)) {
            swap(tree, motion, hook, stack);
        } else {
            hang(tree, motion, hook, stack);
        }
        mode = Mode.HANG;
        carriedSweep = true;
        return true;
    }

    private void sweepCarried(FirTreeBlockEntity tree, TreeMotion motion, ItemStack carried) {
        if (carried.isEmpty() || left <= 0 || !leftButtonHeld()) {
            carriedSweep = false;
            mode = Mode.NONE;
            swept.clear();
            return;
        }
        cursorPoint().map(point -> pick(tree, motion, point, false)).filter(swept::add)
                .ifPresent(hook -> hang(tree, motion, hook, carried));
    }

    /** A point on the line from the camera through the cursor, in scene pixels: where it crosses a level plane near the camera. */
    private java.util.Optional<Vector3f> cursorPoint() {
        java.util.Optional<Vector3f> below = view.cursorOn(eye.y - 16.0F);
        return below.isPresent() ? below : view.cursorOn(eye.y + 16.0F);
    }

    private static boolean leftButtonHeld() {
        return org.lwjgl.glfw.GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(),
                org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
    }

    private static ItemStack carried() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.containerMenu.getCarried();
    }

    private void hovered(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        if (mode != Mode.NONE || java.util.Objects.equals(hook, motion.hovered)) {
            return;
        }
        motion.hovered = hook;
        FirModel.Hook at = hook == null ? null : model.hook(hook);
        if (at != null && !tree.ornaments().has(hook) && !selection().isEmpty()) {
            TreeSounds.hook(tree, motion, at);
        }
    }

    private void start(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        swept.clear();
        if (hook == null) {
            mode = Mode.NONE;
            return;
        }
        ItemStack selection = selection();
        left = selection.getCount();
        boolean taken = tree.ornaments().has(hook) && !motion.hidden.containsKey(hook);
        pressed = hook;
        swept.add(hook);
        if (Screen.hasShiftDown()) {
            mode = Mode.TAKE;
            if (taken) {
                take(tree, motion, hook);
            }
        } else if (taken) {
            if (selection.isEmpty()) {
                mode = Mode.PRESSED;
            } else {
                mode = Mode.HANG;
                swap(tree, motion, hook, selection);
            }
        } else if (!selection.isEmpty()) {
            mode = Mode.HANG;
            hang(tree, motion, hook, selection);
        } else {
            mode = Mode.TAKE;
        }
    }

    private void move(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point) {
        switch (mode) {
            case HANG -> {
                String hook = pick(tree, motion, point, false);
                ItemStack selection = selection();
                if (hook != null && left > 0 && !selection.isEmpty() && swept.add(hook)) {
                    hang(tree, motion, hook, selection);
                }
            }
            case TAKE -> {
                String hook = pick(tree, motion, point, true);
                if (hook != null && swept.add(hook)) {
                    take(tree, motion, hook);
                }
            }
            case PRESSED -> {
                FirModel.Hook hook = model.hook(pressed);
                if (hook != null && off(motion, hook, point, HANGING_MIDDLE) > DRAG_START) {
                    mode = Mode.DRAG;
                }
            }
            case DRAG -> dragTo(tree, motion, point);
            default -> {
            }
        }
    }

    private void end(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point) {
        if (mode == Mode.PRESSED && pressed != null) {
            take(tree, motion, pressed);
        } else if (mode == Mode.DRAG && pressed != null) {
            String target = pick(tree, motion, point, false);
            if (target != null && tree.ornaments().has(pressed)) {
                CompoundTag data = new CompoundTag();
                data.putString(FirStation.FROM, pressed);
                data.putString(FirStation.HOOK, target);
                view.sendAction(FirStation.MOVE, data);
                // It goes on from where it was let go; the old hook is empty from now on.
                motion.flyOn(target, tree.ornaments().get(pressed), new Vector3f(motion.dragAt));
                motion.hide(pressed);
            }
        }
        mode = Mode.NONE;
        pressed = null;
        motion.dragged = null;
        swept.clear();
    }

    /** Keeps the dragged ornament under the cursor: on the upright plane through its hook that faces the camera. */
    private void dragTo(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point) {
        FirModel.Hook hook = model.hook(pressed);
        if (hook == null) {
            return;
        }
        // The stroke's point lies on the plane through the pressed node, which rides with the branch: it is already in scene pixels.
        motion.dragAt.set(point.x() - FirScene.CENTRE, point.y() + HANGING_MIDDLE, point.z() - FirScene.CENTRE);
        motion.dragged = pressed;
    }

    // --- Actions -------------------------------------------------------------------------------------------------------

    private void hang(FirTreeBlockEntity tree, TreeMotion motion, String hook, ItemStack selection) {
        FirModel.Hook at = model.hook(hook);
        if (at == null) {
            return;
        }
        send(FirStation.HANG, hook);
        motion.flyOn(hook, selection, ClientTreeEvents.nearCamera(tree, motion, at));
        view.playGesture("place");
        left--;
    }

    private void swap(FirTreeBlockEntity tree, TreeMotion motion, String hook, ItemStack selection) {
        if (ItemStack.isSameItemSameTags(tree.ornaments().get(hook), selection)) {
            return;
        }
        FirModel.Hook at = model.hook(hook);
        if (at == null) {
            return;
        }
        send(FirStation.SWAP, hook);
        motion.hide(hook);
        motion.flyOn(hook, selection, ClientTreeEvents.nearCamera(tree, motion, at));
        view.playGesture("place");
        left--;
    }

    private void take(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        if (!tree.ornaments().has(hook) || motion.hidden.containsKey(hook)) {
            return;
        }
        send(FirStation.TAKE, hook);
        motion.hide(hook);
        view.playGesture("take");
    }

    private void send(String action, String hook) {
        CompoundTag data = new CompoundTag();
        data.putString(FirStation.HOOK, hook);
        view.sendAction(action, data);
    }

    // --- Finding hooks -------------------------------------------------------------------------------------------------

    /**
     * The hook a sweep is over: of the hooks facing the camera, the one whose line of sight is nearest the cursor's, within
     * {@link #SWEEP_REACH}; taken ones ({@code taken}) are aimed at the middle of their ornament, free ones at the hook.
     */
    private String pick(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point, boolean taken) {
        List<FirModel.Hook> hooks = model.hooks();
        String best = null;
        float bestOff = SWEEP_REACH;
        for (int i = 0; i < hooks.size(); i++) {
            FirModel.Hook hook = hooks.get(i);
            if (!front[i]) {
                continue;
            }
            boolean has = tree.ornaments().has(hook.id()) && !motion.hidden.containsKey(hook.id());
            if (has != taken || !taken && motion.flights.containsKey(hook.id())) {
                continue;
            }
            float off = off(motion, hook, point, taken ? HANGING_MIDDLE : 0.0F);
            if (off < bestOff) {
                bestOff = off;
                best = hook.id();
            }
        }
        return best;
    }

    /** How far (radians) {@code hook} is off the line from the camera through {@code point} (scene pixels). */
    private float off(TreeMotion motion, FirModel.Hook hook, Vector3fc point) {
        return off(motion, hook, point, 0.0F);
    }

    /** {@link #off(TreeMotion, FirModel.Hook, Vector3fc)} for a point {@code below} pixels under the hook. */
    private float off(TreeMotion motion, FirModel.Hook hook, Vector3fc point, float below) {
        Vector3f dir = new Vector3f(point).sub(eye);
        float length = dir.length();
        if (length < 1.0E-4F) {
            return Float.MAX_VALUE;
        }
        dir.div(length);
        Vector3f at = motion.pose.hook(hook, new Vector3f()).add(FirScene.CENTRE, -below, FirScene.CENTRE);
        Vector3f to = at.sub(eye);
        float along = to.dot(dir);
        if (along <= 1.0E-3F) {
            return Float.MAX_VALUE;
        }
        return to.sub(dir.mul(along)).length() / along;
    }

    private static String hookOf(String node) {
        return node != null && node.startsWith(FirScene.NODE) ? node.substring(FirScene.NODE.length()) : null;
    }

    /** What a click hangs: the stack on the cursor, else the one in the hand. */
    static ItemStack selection() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack carried = player.containerMenu.getCarried();
        return carried.isEmpty() ? player.getMainHandItem() : carried;
    }
}
