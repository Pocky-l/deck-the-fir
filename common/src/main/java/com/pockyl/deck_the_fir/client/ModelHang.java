package com.pockyl.deck_the_fir.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.ModelWork;

import java.util.UUID;

/**
 * An ornament hung by the player's model: it carries the ornament in its hand round the tree to the hook, hangs it, and only
 * then does the ornament show on the branch (with its landing, swing and sound). Every client does this by itself, for the
 * local player's own click and for the server's word of another player's, so all see the model hang it.
 *
 * <p>The server keeps the hook at once (the item left the inventory with the click): what waits is only the show, and it
 * never waits for good. The model gone (its player left, went out of sight, the tree broke) shows it at once; a hand that
 * never comes shows it after {@link TreeMotion#WAIT_FOR_HAND} seconds.
 */
final class ModelHang {
    private ModelHang() {
    }

    /**
     * Has the model of {@code player} hang {@code stack} on {@code hook}. False when there is no model at work at this tree on this
     * client: the caller shows the ornament at once, as before.
     */
    static boolean queue(FirTreeBlockEntity tree, TreeMotion motion, FirModel.Hook hook, ItemStack stack, UUID player, Vector3f fallback) {
        BlockPos pos = tree.getBlockPos();
        Vector3f at = motion.pose.hook(hook, new Vector3f());
        Vector3f point = new Vector3f(at).add(FirScene.CENTRE, 0.0F, FirScene.CENTRE);
        String id = hook.id();
        ModelWork[] self = new ModelWork[1];
        ModelWork work = new ModelWork(point, "", stack.copyWithCount(1), 0.0F, hand -> {
            if (motion.handWork.get(id) == self[0]) {
                motion.handWork.remove(id);
                motion.handOf.remove(id);
            }
            motion.hungByHand(id, hand == null ? null : TreeMotion.toModel(hand, pos, TreeMotion.facing(tree), new Vector3f()));
        });
        self[0] = work;
        if (!DiegesisClient.queueWork(pos, player, work)) {
            return false;
        }
        motion.await(id, stack, fallback);
        motion.handWork.put(id, work);
        motion.handOf.put(id, player);
        return true;
    }

    /**
     * The ornament waiting for {@code hook} was taken back before the hand got there: the model is told to forget it (it does
     * not walk there or hang anything) and the ornament is not shown.
     */
    static void forget(FirTreeBlockEntity tree, TreeMotion motion, String hook) {
        ModelWork work = motion.handWork.remove(hook);
        UUID player = motion.handOf.remove(hook);
        motion.stopWaiting(hook);
        if (work != null && player != null) {
            DiegesisClient.cancelWork(tree.getBlockPos(), player, work);
        }
    }
}
