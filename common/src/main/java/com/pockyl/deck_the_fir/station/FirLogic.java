package com.pockyl.deck_the_fir.station;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;

/**
 * The server's side of decorating: every click comes as one action and changes one hook. What is hung comes from the stack
 * on the player's cursor, or from the hand when the cursor is empty; what is taken goes into the inventory, or to the
 * player's feet when it is full.
 */
public final class FirLogic implements StationLogic {
    public FirLogic(StationContext station) {
    }

    @Override
    public void onCustomAction(StationContext station, Player player, String action, CompoundTag data) {
        if (station.level().getBlockEntity(station.pos()) instanceof FirTreeBlockEntity tree) {
            act(tree, player, action, data);
        }
    }

    /** One click of {@code player} on {@code tree}. */
    public static void act(FirTreeBlockEntity tree, Player player, String action, CompoundTag data) {
        String hook = data.getString(FirStation.HOOK);
        switch (action) {
            case FirStation.HANG -> hang(tree, player, hook);
            case FirStation.TAKE -> giveBack(player, tree.take(hook, player));
            case FirStation.SWAP -> {
                ItemStack source = selection(player);
                if (!source.isEmpty() && tree.ornaments().has(hook)) {
                    ItemStack old = tree.ornaments().get(hook);
                    if (!ItemStack.isSameItemSameTags(old, source)) {
                        tree.ornaments().remove(hook);
                        tree.hang(hook, source, player);
                        source.shrink(1);
                        giveBack(player, old);
                    }
                }
            }
            case FirStation.MOVE -> tree.move(data.getString(FirStation.FROM), hook, player);
            default -> {
            }
        }
        player.containerMenu.broadcastChanges();
    }

    private static void hang(FirTreeBlockEntity tree, Player player, String hook) {
        ItemStack source = selection(player);
        if (!source.isEmpty() && tree.hang(hook, source, player)) {
            source.shrink(1);
        }
    }

    /** What a click hangs: the stack on the cursor, else the one in the hand. */
    static ItemStack selection(Player player) {
        ItemStack carried = player.containerMenu.getCarried();
        return carried.isEmpty() ? player.getMainHandItem() : carried;
    }

    private static void giveBack(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
