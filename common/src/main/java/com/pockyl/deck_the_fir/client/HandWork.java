package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.client.HandFeel;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.TrackedHand;

import java.util.List;
import java.util.Optional;

/**
 * The tree decorated by tracked hands (VR): no cursor, no station camera, the player walks round the tree and works with
 * their own hands. All of it is judged by where the palms are, never by the hook nodes, which are switched off meanwhile.
 *
 * <ul>
 *   <li>A thing in the fist (taken from the inventory board) brought to a branch tip: the nearest free hook shows it
 *   see-through with its spark and a tick in the hand; opening the hand there hangs one of it.</li>
 *   <li>An empty hand at an ornament lights it up; a grip takes it off into the fist, to be hung elsewhere, put back on the
 *   board or thrown.</li>
 *   <li>The dressing box's red bauble floats beside the tree on the player's side at chest height; a grip at it opens the box
 *   as a panel before the eyes.</li>
 * </ul>
 */
final class HandWork {
    /** How near a free hook the palm must be to hang there, and an ornament's middle to take it, model pixels. */
    private static final float HANG_REACH = 7.0F;
    private static final float TAKE_REACH = 5.5F;
    /**
     * The hook a hand is at stays its own until another is this much nearer, or the hand this much beyond the reach, model
     * pixels: on a dense tree it never flickers between two neighbours as the hand trembles.
     */
    private static final float KEEP = 1.5F;
    /** Model pixels from a hook down to the middle of what hangs on it. */
    private static final float HANGING_MIDDLE = 5.0F;
    /** How near the dressing bauble the palm takes hold of it, and how far outside the branches it floats, model pixels. */
    private static final float DRESS_REACH = 3.5F;
    private static final float DRESS_OUT = 5.0F;
    /** The bauble's height under the eyes, model pixels (about the chest), and how fast it comes round after the player. */
    private static final float DRESS_UNDER_EYES = 9.0F;
    private static final float DRESS_FOLLOW = 2.5F;
    /** How far to the side of the eyes the bauble is aimed at, blocks. */
    private static final float DRESS_ASIDE = 0.5F;
    /** Branches this much over or under the bauble's height count for how far out it floats, model pixels. */
    private static final float DRESS_BAND = 8.0F;

    private final StationView view;
    /** Per hand: the hook it would hang on (a thing in the fist) or take from (an empty hand), null for none. */
    private final String[] targets = new String[InteractionHand.values().length];
    private final boolean[] hangs = new boolean[targets.length];
    private final boolean[] atDress = new boolean[targets.length];
    private final Vector3f palm = new Vector3f();
    private final Vector3f at = new Vector3f();
    private float dressAngle = Float.NaN;
    /** The hook the library is laying the fist's thing on just now ({@link Decorating#onItemClick}), else null. */
    String hangingOn;
    InteractionHand hangingFrom;

    HandWork(StationView view) {
        this.view = view;
    }

    /** Whether the station is worked by tracked hands now. */
    boolean active() {
        return view.trackedHand().isPresent();
    }

    void frame(FirTreeBlockEntity tree, TreeMotion motion, float deltaSeconds) {
        FirModel model = motion.pose.model();
        placeDress(tree, motion, model, deltaSeconds);
        String shown = null;
        ItemStack preview = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            int i = hand.ordinal();
            Optional<TrackedHand> tracked = view.trackedHand(hand);
            String target = null;
            boolean hang = false;
            boolean dress = false;
            ItemStack fist = view.inFist(hand);
            if (tracked.isPresent()) {
                palmOf(tree, tracked.get().position(), palm);
                if (!fist.isEmpty()) {
                    target = kept(nearestFree(tree, motion, model, palm, HANG_REACH + KEEP), targets[i], hangs[i], true, tree, motion, model);
                    hang = true;
                    if (target != null) {
                        // The thing shows on the hook instead, as it will hang.
                        view.hideInFist(hand);
                    }
                } else if (!tracked.get().closed()) {
                    target = kept(nearestTaken(tree, motion, model, palm, TAKE_REACH + KEEP), targets[i], hangs[i], false, tree, motion, model);
                    dress = motion.dressAt != null && palm.distance(motion.dressAt) < DRESS_REACH;
                }
            }
            if (target != null && !target.equals(targets[i])) {
                view.feelHand(hand, HandFeel.TICK, 0.6F);
                FirModel.Hook hook = model.hook(target);
                if (hang && hook != null) {
                    TreeSounds.hook(tree, motion, hook);
                }
            }
            if (dress && !atDress[i]) {
                view.feelHand(hand, HandFeel.TICK, 0.8F);
            }
            targets[i] = target;
            hangs[i] = hang;
            atDress[i] = dress;
            // A thing about to be hung shows before an ornament about to be taken.
            if (target != null && (shown == null || hang && preview.isEmpty())) {
                shown = target;
                preview = hang ? fist : ItemStack.EMPTY;
            }
        }
        motion.hovered = shown;
        motion.preview = preview;
        motion.previewSolid = !preview.isEmpty();
        motion.dragged = null;
        motion.dressLit = atDress[0] || atDress[1];
    }

    /**
     * A grip: at an ornament it comes off into the fist; at the dressing bauble the box opens. False for a grip at nothing of the
     * tree, which the library may still use.
     */
    boolean grip(FirTreeBlockEntity tree, TreeMotion motion, InteractionHand hand, Decorating decorating) {
        Optional<TrackedHand> tracked = view.trackedHand(hand);
        if (tracked.isEmpty()) {
            return false;
        }
        palmOf(tree, tracked.get().position(), palm);
        String hook = nearestTaken(tree, motion, motion.pose.model(), palm, TAKE_REACH + KEEP);
        float toDress = motion.dressAt == null ? Float.MAX_VALUE : palm.distance(motion.dressAt);
        // Whichever is nearer the palm: an ornament hung by the bauble is still taken, not the box opened.
        if (toDress < DRESS_REACH && (hook == null || toDress < hookDistance)) {
            view.feelHand(hand, HandFeel.POP, 1.0F);
            decorating.openDressing();
            return true;
        }
        if (hook == null) {
            return false;
        }
        ItemStack stack = tree.ornaments().get(hook).copy();
        if (!decorating.takeOff(tree, motion, hook)) {
            return false;
        }
        // The server gives it into the inventory; the fist holds it from then on, as a thing to hang elsewhere or put away.
        view.takeIntoHand(hand, stack);
        view.feelHand(hand, HandFeel.POP, 1.0F);
        return true;
    }

    /**
     * The hand opened with {@code stack} in its fist: at a free hook one of it is hung there. False anywhere else: the library
     * lets it fall or fly as usual (onto the tree's block it goes back into its stack).
     */
    boolean letGo(FirTreeBlockEntity tree, TreeMotion motion, InteractionHand hand) {
        Optional<TrackedHand> tracked = view.trackedHand(hand);
        if (tracked.isEmpty()) {
            return false;
        }
        palmOf(tree, tracked.get().position(), palm);
        FirModel model = motion.pose.model();
        // The hook it showed on, if still free.
        int i = hand.ordinal();
        String hook = hangs[i] && targets[i] != null && isFree(tree, motion, targets[i]) ? targets[i] : nearestFree(tree, motion, model, palm, HANG_REACH);
        int index = hook == null ? -1 : model.hooks().indexOf(model.hook(hook));
        if (index < 0) {
            return false;
        }
        // The library puts the stack on the cursor and offers it to the hook's node: Decorating.onItemClick hangs one there.
        hangingOn = hook;
        hangingFrom = hand;
        try {
            return view.layFromHand(hand, FirScene.NODE + index, 1) > 0;
        } finally {
            hangingOn = null;
            hangingFrom = null;
        }
    }

    /** Where a hung ornament starts from: the palm of the hand that let it go, model pixels. */
    Vector3f handOrigin(FirTreeBlockEntity tree, InteractionHand hand, Vector3f out) {
        Optional<TrackedHand> tracked = view.trackedHand(hand);
        if (tracked.isEmpty()) {
            return null;
        }
        return palmOf(tree, tracked.get().position(), out);
    }

    void end(TreeMotion motion) {
        java.util.Arrays.fill(targets, null);
        java.util.Arrays.fill(atDress, false);
        motion.dressAt = null;
        motion.dressLit = false;
        dressAngle = Float.NaN;
    }

    /** A point of the station (its pixels, as a tracked hand is given) in the tree's model pixels. */
    private Vector3f palmOf(FirTreeBlockEntity tree, Vector3fc station, Vector3f out) {
        Vec3 world = view.toWorld(station.x(), station.y(), station.z());
        return TreeMotion.toModel(world, tree.getBlockPos(), TreeMotion.facing(tree), out);
    }

    /** Whether a grip of the hand would be the tree's: an empty open hand at an ornament or at the dressing bauble. */
    boolean wants(InteractionHand hand) {
        int i = hand.ordinal();
        return atDress[i] || targets[i] != null && !hangs[i];
    }

    /**
     * Of the hook found ({@code found}, within the reach and its margin) and the hook the hand was at ({@code before}): the one
     * before while it is still within the reach and its margin and not {@link #KEEP} further than the found one; else the found
     * one if it is within the reach itself.
     */
    private String kept(String found, String before, boolean beforeHung, boolean hang, FirTreeBlockEntity tree, TreeMotion motion,
            FirModel model) {
        float reach = hang ? HANG_REACH : TAKE_REACH;
        float foundDistance = found == null ? Float.MAX_VALUE : lastDistance;
        if (before != null && beforeHung == hang && (hang ? isFree(tree, motion, before) : isTaken(tree, motion, before))) {
            FirModel.Hook hook = model.hook(before);
            if (hook != null) {
                float distance = motion.pose.hook(hook, at).add(0.0F, hang ? 0.0F : -HANGING_MIDDLE, 0.0F).distance(palm);
                if (distance < reach + KEEP && distance <= foundDistance + KEEP) {
                    return before;
                }
            }
        }
        return found != null && foundDistance < reach ? found : null;
    }

    private static boolean isFree(FirTreeBlockEntity tree, TreeMotion motion, String id) {
        return !tree.ornaments().has(id) && !motion.waitsFor(id) && !motion.flights.containsKey(id) && !motion.hidden.containsKey(id);
    }

    private static boolean isTaken(FirTreeBlockEntity tree, TreeMotion motion, String id) {
        return tree.ornaments().has(id) && !motion.hidden.containsKey(id) || motion.waitsFor(id);
    }

    /** How far from its point the last nearest hook was, model pixels. */
    private float lastDistance;

    private String nearestFree(FirTreeBlockEntity tree, TreeMotion motion, FirModel model, Vector3fc point, float reach) {
        String best = null;
        float bestDistance = reach;
        for (FirModel.Hook hook : model.hooks()) {
            String id = hook.id();
            if (!isFree(tree, motion, id)) {
                continue;
            }
            float distance = motion.pose.hook(hook, at).distance(point);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = id;
            }
        }
        lastDistance = bestDistance;
        return best;
    }

    /** How far the last {@link #nearestTaken} found its ornament from the point, model pixels. */
    private float hookDistance;

    private String nearestTaken(FirTreeBlockEntity tree, TreeMotion motion, FirModel model, Vector3fc point, float reach) {
        String best = null;
        float bestDistance = reach;
        for (FirModel.Hook hook : model.hooks()) {
            String id = hook.id();
            if (!isTaken(tree, motion, id)) {
                continue;
            }
            float distance = motion.pose.hook(hook, at).add(0.0F, -HANGING_MIDDLE, 0.0F).distance(point);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = id;
            }
        }
        hookDistance = bestDistance;
        lastDistance = bestDistance;
        return best;
    }

    /**
     * The dressing bauble floats just outside the branches on the player's side, a little to their right (the main hand's), at
     * their chest, and comes round after them as they walk round the tree: the branches straight before them stay free.
     */
    private void placeDress(FirTreeBlockEntity tree, TreeMotion motion, FirModel model, float deltaSeconds) {
        LocalPlayer player = Minecraft.getInstance().player;
        List<FirModel.Hook> hooks = model.hooks();
        if (player == null || hooks.isEmpty()) {
            motion.dressAt = null;
            return;
        }
        Vector3f eye = TreeMotion.toModel(player.getEyePosition(), tree.getBlockPos(), TreeMotion.facing(tree), new Vector3f());
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        float side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? DRESS_ASIDE : -DRESS_ASIDE;
        Vec3 aside = player.getEyePosition().add(-Mth.cos(yaw) * side, 0.0, -Mth.sin(yaw) * side);
        Vector3f toward = TreeMotion.toModel(aside, tree.getBlockPos(), TreeMotion.facing(tree), new Vector3f());
        float wanted = (float) Math.atan2(toward.x, toward.z);
        if (Float.isNaN(dressAngle)) {
            dressAngle = wanted;
        } else {
            dressAngle += Mth.wrapDegrees((float) Math.toDegrees(wanted - dressAngle)) * Mth.DEG_TO_RAD
                    * Math.min(1.0F, deltaSeconds * DRESS_FOLLOW);
        }
        float top = 0.0F;
        for (FirModel.Hook hook : hooks) {
            top = Math.max(top, motion.pose.hook(hook, at).y);
        }
        float y = Math.clamp(eye.y - DRESS_UNDER_EYES, 6.0F, Math.max(6.0F, top - 6.0F));
        float widest = 0.0F;
        float widestNear = 0.0F;
        for (FirModel.Hook hook : hooks) {
            motion.pose.hook(hook, at);
            float out = (float) Math.sqrt(at.x * at.x + at.z * at.z);
            widest = Math.max(widest, out);
            if (Math.abs(at.y - y) < DRESS_BAND) {
                widestNear = Math.max(widestNear, out);
            }
        }
        float radius = (widestNear > 0.0F ? widestNear : widest) + DRESS_OUT;
        if (motion.dressAt == null) {
            motion.dressAt = new Vector3f();
        }
        motion.dressAt.set(Mth.sin(dressAngle) * radius, y, Mth.cos(dressAngle) * radius);
    }
}
