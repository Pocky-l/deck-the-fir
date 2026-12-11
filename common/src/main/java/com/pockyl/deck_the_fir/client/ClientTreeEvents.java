package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity.Change;
import com.pockyl.deck_the_fir.tree.Ornaments;
import com.pockyl.deck_the_fir.tree.TreeEvents;

/**
 * What this client shows when a tree changes: the ornament flies from the hands of whoever hung it, back to whoever took it,
 * from one hook to another; the branch answers. The local player's own clicks already started theirs ({@link Decorating}).
 */
final class ClientTreeEvents implements TreeEvents {
    @Override
    public void changed(FirTreeBlockEntity tree, Ornaments before, Change change) {
        TreeMotion motion = TreeMotion.of(tree);
        FirModel model = motion.pose.model();
        FirModel.Hook hook = model.hook(change.hook());
        if (hook == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean mine = minecraft.player != null && change.player() == minecraft.player.getId();
        Entity by = change.player() >= 0 && tree.getLevel() != null ? tree.getLevel().getEntity(change.player()) : null;
        switch (change.kind()) {
            case HANG -> {
                motion.reveal(hook.id());
                ItemStack old = before.get(hook.id());
                if (!old.isEmpty()) {
                    left(tree, motion, hook, old, mine, by);
                }
                ItemStack now = tree.ornaments().get(hook.id());
                if (!now.isEmpty() && !mine && by instanceof net.minecraft.world.entity.player.Player player && !motion.waitsFor(hook.id())
                        && ModelHang.queue(tree, motion, hook, now, player.getUUID(), handOf(tree, by))) {
                    // Another player's model carries it there and hangs it; it shows when it does.
                } else if (!now.isEmpty()) {
                    motion.flyOn(hook.id(), now, mine || by == null ? nearCamera(tree, motion, hook) : handOf(tree, by));
                }
                if (!before.isFull(tree.model()) && tree.ornaments().isFull(tree.model())) {
                    motion.celebrate();
                    FirFigures.celebrate(tree.getBlockPos());
                }
            }
            case TAKE -> {
                motion.reveal(hook.id());
                ModelHang.forget(tree, motion, hook.id());
                left(tree, motion, hook, before.get(hook.id()), mine, by);
            }
            case MOVE -> {
                FirModel.Hook from = model.hook(change.from());
                ItemStack now = tree.ornaments().get(hook.id());
                if (from != null && !now.isEmpty()) {
                    motion.reveal(from.id());
                    motion.kickUp(from.id());
                    motion.flyOn(hook.id(), now, motion.pose.hook(from, new Vector3f()));
                }
            }
            default -> {
            }
        }
    }

    /** Dressed: the branches give a little as the garland goes on or comes off, and rustle. */
    @Override
    public void dressed(FirTreeBlockEntity tree, com.pockyl.deck_the_fir.tree.Decor.Kind kind, boolean on, int by) {
        TreeMotion.of(tree).shake(tree, on ? 0.3F : 0.18F);
        Entity who = by >= 0 && tree.getLevel() != null ? tree.getLevel().getEntity(by) : null;
        if (who != null) {
            FirFigures.dressed(tree.getBlockPos(), who.getUUID(), on);
        }
        net.minecraft.core.BlockPos pos = tree.getBlockPos();
        TreeSounds.brushed(tree, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, on ? 0.7F : 0.45F);
    }

    /** Grown or cut back: it springs to its new size ({@link TreeMotion#grown}), rustling, its needles flying. */
    @Override
    public void resized(FirTreeBlockEntity tree) {
        TreeMotion.of(tree).shake(tree, 0.5F);
        TreeSounds.shaken(tree);
        TreeEffects.shaken(tree);
    }

    @Override
    public void shaken(FirTreeBlockEntity tree, int strength) {
        TreeMotion.of(tree).shake(tree, Math.min(1.5F, 0.6F + strength * 0.2F));
        TreeSounds.shaken(tree);
        TreeEffects.shaken(tree);
    }

    /** An ornament left its hook: the branch springs up; another player's flies off to them, the local player's own goes into the inventory. */
    private static void left(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook, ItemStack old, boolean mine, Entity by) {
        if (old.isEmpty()) {
            return;
        }
        motion.kickUp(hook.id());
        TreeSounds.taken(tree, motion, hook);
        if (!mine && by != null) {
            motion.flyOff(old, motion.pose.hook(hook, new Vector3f()), () -> handOf(tree, by));
        }
    }

    /** Where a thing the local player hangs comes from: just below the camera, a little way towards the hook. */
    static Vector3f nearCamera(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook) {
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f eye = TreeMotion.toModel(camera.getPosition(), tree.getBlockPos(), TreeMotion.facing(tree), new Vector3f());
        Vector3f end = motion.pose.hook(hook, new Vector3f());
        return eye.add(0.0F, -7.0F, 0.0F).lerp(end, 0.25F);
    }

    /** About where a player's hand is, in the tree's model pixels. */
    static Vector3f handOf(FirTreeBlockEntity tree, Entity entity) {
        Vec3 hand = entity.getEyePosition().add(entity.getLookAngle().scale(0.4)).subtract(0.0, 0.45, 0.0);
        return TreeMotion.toModel(hand, tree.getBlockPos(), TreeMotion.facing(tree), new Vector3f());
    }
}
