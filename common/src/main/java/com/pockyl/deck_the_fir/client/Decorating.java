package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.pockyl.deck_the_fir.station.FirStation;
import com.pockyl.deck_the_fir.tree.Decor;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.client.NodeView;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The local player decorating a tree. Each hook is a node of the scene that rides on its branch; the hooks on the far side
 * of the trunk are switched off, so a press there turns the tree instead.
 *
 * <ul>
 *   <li>A click on a free hook hangs one of the stack on the cursor, never more, however long the button is held. What the
 *   hand holds is never hung: a sword or a torch in the hand is not meant for the tree; the player picks what to hang
 *   onto the cursor.</li>
 *   <li>A right click or a Shift click on an ornament takes it off at once, also one still waiting for the model's hand;
 *   held down and swept, every ornament passed comes off.</li>
 *   <li>A plain click on an ornament with nothing on the cursor takes it back too; dragged, it goes along to the free hook it
 *   is let go over. With something on the cursor, a click on an ornament swaps the two.</li>
 * </ul>
 */
final class Decorating implements StationBehavior {
    /** How far off a hook's line of sight (radians) a sweep still finds it. */
    private static final float SWEEP_REACH = 0.075F;
    /** How far (radians) the cursor must leave a pressed ornament before it is dragged instead of taken. */
    private static final float DRAG_START = 0.05F;
    /** Model pixels from a hook down to the middle of what hangs on it, where a sweep aims for a taken hook. */
    private static final float HANGING_MIDDLE = 5.0F;

    private enum Mode { NONE, TAKE, PRESSED, DRAG }

    private final StationView view;
    /** The shape of the tree at this station; a tree whose seed the server sends later is taken up in {@link #frame}. */
    private FirModel model;
    private final NodeView[] nodes;
    private final boolean[] front;
    private final ItemStack[] tooltips;
    private Mode mode = Mode.NONE;
    private String pressed;
    /** Ornaments this taking sweep already took off. */
    private final Set<String> swept = new HashSet<>();
    /** The camera, in scene pixels, and the station's axes in the world, set each frame. */
    private final Vector3f eye = new Vector3f();
    private final Matrix3f toScene = new Matrix3f();
    private Vec3 origin = Vec3.ZERO;
    private final Vector3f scratch = new Vector3f();
    /** The tree worked by tracked hands (VR). */
    private final HandWork hands;
    private DecorPanel panel;

    Decorating(StationView view) {
        this.view = view;
        this.hands = new HandWork(view);
        FirTreeBlockEntity tree = tree();
        model = tree != null ? tree.model() : FirModel.of(0L, FirSize.MEDIUM);
        int slots = java.util.Arrays.stream(FirSize.values()).mapToInt(size -> size.maxHooks).max().orElse(0);
        nodes = new NodeView[slots];
        front = new boolean[slots];
        tooltips = new ItemStack[slots];
        // Every node starts switched on; the frame switches off those this tree has no hook for.
        java.util.Arrays.fill(front, true);
    }

    private FirTreeBlockEntity tree() {
        return view.level() != null && view.level().getBlockEntity(view.pos()) instanceof FirTreeBlockEntity tree ? tree : null;
    }

    @Override
    public void onOpen(StationView view) {
        view.showOverlay(panel());
    }

    private DecorPanel panel() {
        if (panel == null) {
            panel = new DecorPanel(this::tree, this);
        }
        return panel;
    }

    /** The dressing box for tracked hands (VR): there is no screen of the station's, so it opens as a panel of its own. */
    void openDressing() {
        Minecraft.getInstance().setScreen(new DressingScreen(panel()));
    }

    // --- Dressing the tree from the panel -------------------------------------------------------------------------------

    void addPiece(Decor.Piece piece) {
        CompoundTag data = new CompoundTag();
        data.put(FirStation.PIECE, piece.save());
        dress(FirStation.ADD, data, decor -> decor.add(piece));
    }

    void setPiece(Decor.Piece piece) {
        CompoundTag data = new CompoundTag();
        data.put(FirStation.PIECE, piece.save());
        dress(FirStation.SET, data, decor -> decor.set(piece));
    }

    void removePiece(Decor.Piece piece) {
        CompoundTag data = new CompoundTag();
        data.putInt(FirStation.PIECE_ID, piece.id());
        dress(FirStation.REMOVE, data, decor -> decor.remove(piece.id()));
    }

    /** Puts on {@code pieces} instead of what the tree wears: a ready dress, or a step back. */
    void dressAll(List<Decor.Piece> pieces) {
        CompoundTag data = new CompoundTag();
        ListTag list = new ListTag();
        for (Decor.Piece piece : pieces) {
            list.add(piece.save());
        }
        data.put(FirStation.PIECES, list);
        dress(FirStation.ALL, data, decor -> decor.setAll(pieces));
    }

    /**
     * Changes the tree's decorations: at once here (the tree shows it while the server's word is on its way) and on the server
     * for everyone.
     */
    private void dress(String op, CompoundTag data, Predicate<Decor> edit) {
        FirTreeBlockEntity tree = tree();
        if (tree == null || !edit.test(tree.decor())) {
            return;
        }
        data.putString(FirStation.OP, op);
        view.sendAction(FirStation.DECOR, data);
    }

    @Override
    public void onSceneReady(StationView view) {
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = view.node(FirScene.NODE + i).orElse(null);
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
            hands.end(motion);
        }
        mode = Mode.NONE;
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
        if (model != tree.model()) {
            model = tree.model();
            java.util.Arrays.fill(tooltips, null);
        }
        // Worked by tracked hands (VR) the palms find the hooks, never the nodes: they still ride their branches, switched off.
        boolean byHand = hands.active();
        if (!byHand && motion.dressAt != null) {
            hands.end(motion);
        }
        locateCamera();
        List<FirModel.Hook> hooks = model.hooks();
        Vector3f at = scratch;
        for (int i = 0; i < nodes.length; i++) {
            NodeView node = nodes[i];
            if (node == null) {
                continue;
            }
            if (i >= hooks.size()) {
                if (front[i]) {
                    node.setEnabled(false);
                    node.setTooltip(null);
                    front[i] = false;
                }
                continue;
            }
            FirModel.Hook hook = hooks.get(i);
            motion.pose.hook(hook, at);
            // moveTo is by how far from the node's place, which is the same for every node.
            node.moveTo(at.x - FirScene.REST.x(), at.y - FirScene.REST.y(), at.z - FirScene.REST.z(), 0.0F);
            // Only the half of the tree that faces the camera: a hook behind the trunk would be hung on through the needles.
            float dx = at.x + FirScene.CENTRE - CENTRE_X;
            float dz = at.z + FirScene.CENTRE - CENTRE_Z;
            boolean faces = !byHand && (hook.isTop() || dx * (eye.x - CENTRE_X) + dz * (eye.z - CENTRE_Z) > -4.0F);
            if (faces != front[i]) {
                node.setEnabled(faces);
                front[i] = faces;
            }
            ItemStack hanging = tree.ornaments().get(hook.id());
            if (byHand) {
                continue;
            }
            if (tooltips[i] != hanging) {
                tooltips[i] = hanging;
                if (hanging.isEmpty()) {
                    node.setTooltip(null);
                } else {
                    node.setTooltipItem(hanging);
                }
            }
        }
        if (byHand) {
            mode = Mode.NONE;
            hands.frame(tree, motion, deltaSeconds);
            return;
        }
        ItemStack carried = carried();
        if (!carried.isEmpty() && mode == Mode.NONE) {
            motion.previewSolid = false;
            // Nodes are not hovered with a stack on the cursor: the hook under it is found here, as a click finds it. Over one that
            // is taken nothing shows see-through: a click swaps there.
            hovered(tree, motion, cursorPoint().map(point -> under(tree, motion, point, false)).orElse(null));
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
        } else if (event instanceof SceneEvent.Stroke stroke && (stroke.button() == 0 || stroke.button() == 1)) {
            String hook = hookOf(stroke.node());
            switch (stroke.phase()) {
                case HOVER -> hovered(tree, motion, hook);
                case START -> start(tree, motion, hook, stroke.button());
                case MOVE -> move(tree, motion, stroke.point());
                case END -> end(tree, motion, stroke.point());
            }
        }
    }

    /**
     * A press on a hook with a stack on the cursor, or that stack let go over a hook after it was dragged out of the hotbar:
     * hangs one, or swaps; a right press or one with Shift takes off what hangs there instead. One press, one ornament: a held
     * button hangs nothing more, so a slip of the mouse never fills a row of hooks.
     */
    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        FirTreeBlockEntity tree = tree();
        if (hands.hangingOn != null) {
            // Laid from a tracked hand's fist: hung on the hook the palm was at, whatever button the library pressed with.
            if (tree == null || stack.isEmpty()) {
                return false;
            }
            hangByHand(tree, TreeMotion.of(tree), hands.hangingOn, stack);
            return true;
        }
        String hook = hookOf(node);
        if (tree == null || hook == null || stack.isEmpty() || mode != Mode.NONE) {
            return false;
        }
        TreeMotion motion = TreeMotion.of(tree);
        if (button == 1 || shift) {
            return take(tree, motion, takeTarget(tree, motion, hook));
        }
        if (button != 0) {
            return false;
        }
        hook = aimed(tree, motion, hook);
        if (motion.waitsFor(hook)) {
            // The model is on its way to hang one there.
            return true;
        }
        if (takenHere(tree, motion, hook)) {
            swap(tree, motion, hook, stack);
        } else {
            hang(tree, motion, hook, stack);
        }
        return true;
    }

    @Override
    public boolean onHandGrip(StationView view, net.minecraft.world.InteractionHand hand, String node) {
        FirTreeBlockEntity tree = tree();
        return tree != null && hands.grip(tree, TreeMotion.of(tree), hand, this);
    }

    @Override
    public boolean wantsHand(StationView view, net.minecraft.world.InteractionHand hand) {
        return hands.wants(hand);
    }

    @Override
    public boolean onHandLetGo(StationView view, net.minecraft.world.InteractionHand hand, ItemStack stack) {
        FirTreeBlockEntity tree = tree();
        return tree != null && hands.letGo(tree, TreeMotion.of(tree), hand);
    }

    /** A point on the line from the camera through the cursor, in scene pixels: where it crosses a level plane near the camera. */
    private java.util.Optional<Vector3f> cursorPoint() {
        java.util.Optional<Vector3f> below = view.cursorOn(eye.y - 16.0F);
        return below.isPresent() ? below : view.cursorOn(eye.y + 16.0F);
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

    /**
     * A press with nothing on the cursor ({@code button} 0 left, 1 right). Right, or left with Shift: off at once, and every
     * ornament passed while the button is held. Left on an ornament: a click takes it back, a drag carries it. Left on a free
     * hook: nothing, an empty cursor hangs nothing.
     */
    private void start(FirTreeBlockEntity tree, TreeMotion motion, String hook, int button) {
        swept.clear();
        pressed = null;
        mode = Mode.NONE;
        if (hook == null) {
            return;
        }
        if (button == 1 || Screen.hasShiftDown()) {
            mode = Mode.TAKE;
            String target = takeTarget(tree, motion, hook);
            swept.add(target);
            take(tree, motion, target);
            return;
        }
        String target = aimed(tree, motion, hook);
        if (takenHere(tree, motion, target) && !motion.waitsFor(target)) {
            pressed = target;
            mode = Mode.PRESSED;
        }
    }

    private void move(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point) {
        switch (mode) {
            case TAKE -> {
                String hook = under(tree, motion, point, true);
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
        hangOne(tree, motion, at, selection);
    }

    private void swap(FirTreeBlockEntity tree, TreeMotion motion, String hook, ItemStack selection) {
        if (ItemStack.isSameItemSameComponents(tree.ornaments().get(hook), selection)) {
            return;
        }
        FirModel.Hook at = model.hook(hook);
        if (at == null) {
            return;
        }
        send(FirStation.SWAP, hook);
        motion.hide(hook);
        hangOne(tree, motion, at, selection);
    }

    /**
     * One of {@code selection} goes onto {@code hook}: the local player's model carries it there and hangs it, and only then does
     * it show; where the model cannot (it is not animated here) it flies there from the camera at once, as before.
     */
    private void hangOne(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook, ItemStack selection) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vector3f fromCamera = ClientTreeEvents.nearCamera(tree, motion, hook);
        if (player == null || !ModelHang.queue(tree, motion, hook, selection, player.getUUID(), fromCamera)) {
            motion.flyOn(hook.id(), selection, fromCamera);
        }
    }

    /**
     * One of {@code stack} hung by a tracked hand: the hand is there already, so it goes on from the palm at once, without the
     * model's walk.
     */
    private void hangByHand(FirTreeBlockEntity tree, TreeMotion motion, String hook, ItemStack stack) {
        FirModel.Hook at = model.hook(hook);
        if (at == null) {
            return;
        }
        send(FirStation.HANG, hook);
        Vector3f from = hands.hangingFrom == null ? null : hands.handOrigin(tree, hands.hangingFrom, new Vector3f());
        motion.flyOn(hook, stack, from != null ? from : ClientTreeEvents.nearCamera(tree, motion, at));
    }

    /** Takes what hangs on {@code hook} off at once for a tracked hand; false for nothing there. */
    boolean takeOff(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        return take(tree, motion, hook);
    }

    /**
     * Takes what hangs on {@code hook} off at once, back to the inventory: no walk, no waiting for the model. One still on its
     * way in the model's hand (see-through on its branch) comes back too, and the model forgets it. False for nothing there.
     */
    /**
     * The ornament a take means: the one on the pressed hook, or on its way there; else the one nearest the cursor's line, as a
     * sweep picks (the branches sway, and a press on an ornament can land on the free hook beside it).
     */
    private String takeTarget(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        if (takenHere(tree, motion, hook) || motion.waitsFor(hook)) {
            return hook;
        }
        return cursorPoint().map(point -> pick(tree, motion, point, true)).orElse(hook);
    }

    private boolean take(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        if (hook == null) {
            return false;
        }
        if (motion.waitsFor(hook)) {
            send(FirStation.TAKE, hook);
            ModelHang.forget(tree, motion, hook);
            return true;
        }
        if (!takenHere(tree, motion, hook)) {
            return false;
        }
        send(FirStation.TAKE, hook);
        motion.hide(hook);
        return true;
    }

    /** Whether an ornament hangs on {@code hook} as far as this client shows: not one just taken. */
    private static boolean takenHere(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        return tree.ornaments().has(hook) && !motion.hidden.containsKey(hook);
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
            if (has != taken || !taken && motion.flights.containsKey(hook.id()) || motion.waitsFor(hook.id())) {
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

    /**
     * The hook a sweep is over, as {@link #pick} finds it, but only when it is the one nearest the cursor of all the hooks facing
     * the camera, free or taken: a click on one hook never goes on to its free neighbour while the button is still down, and a
     * sweep works one hook at a time, the one under the cursor.
     */
    private String under(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point, boolean taken) {
        String hook = nearest(tree, motion, point);
        if (hook == null) {
            return null;
        }
        // A hook the model is on its way to counts as taken (it can be taken back), one just taken as neither.
        boolean waits = motion.waitsFor(hook);
        boolean fits = taken ? takenHere(tree, motion, hook) || waits
                : !tree.ornaments().has(hook) && !waits && !motion.flights.containsKey(hook) && !motion.hidden.containsKey(hook);
        return fits ? hook : null;
    }

    /** Of the hooks facing the camera, free or taken, the one nearest the cursor, within {@link #SWEEP_REACH}. */
    private String nearest(FirTreeBlockEntity tree, TreeMotion motion, Vector3fc point) {
        List<FirModel.Hook> hooks = model.hooks();
        String best = null;
        float bestOff = SWEEP_REACH;
        for (int i = 0; i < hooks.size(); i++) {
            FirModel.Hook hook = hooks.get(i);
            if (!front[i]) {
                continue;
            }
            float off = off(motion, hook, point, takenHere(tree, motion, hook.id()) ? HANGING_MIDDLE : 0.0F);
            if (off < bestOff) {
                bestOff = off;
                best = hook.id();
            }
        }
        return best;
    }

    /**
     * The hook a press means: the one nearest the cursor, which the preview shows too, else {@code hook}, the one whose box was
     * pressed. The boxes are large and overlap, on a little tree most of all, and the one in front is seldom the one aimed at.
     */
    private String aimed(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        return cursorPoint().map(point -> nearest(tree, motion, point)).orElse(hook);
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

    /** The hook of this tree a node stands for; null for another node or one this tree has no hook for. */
    private String hookOf(String node) {
        if (node == null || !node.startsWith(FirScene.NODE)) {
            return null;
        }
        try {
            int index = Integer.parseInt(node.substring(FirScene.NODE.length()));
            return index >= 0 && index < model.hooks().size() ? model.hooks().get(index).id() : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * What a click hangs: the stack on the cursor only. What the hand holds is never hung: an item selected in the hotbar is
     * there for the world, not for the tree.
     */
    static ItemStack selection() {
        return carried();
    }
}
