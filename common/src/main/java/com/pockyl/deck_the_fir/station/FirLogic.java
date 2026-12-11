package com.pockyl.deck_the_fir.station;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import com.pockyl.deck_the_fir.tree.Decor;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;

import java.util.ArrayList;
import java.util.List;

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
        String hook = data.getStringOr(FirStation.HOOK, "");
        switch (action) {
            case FirStation.HANG -> hang(tree, player, hook);
            case FirStation.TAKE -> giveBack(player, tree.take(hook, player));
            case FirStation.SWAP -> {
                ItemStack source = selection(player);
                if (!source.isEmpty() && tree.ornaments().has(hook)) {
                    ItemStack old = tree.ornaments().get(hook);
                    if (!ItemStack.isSameItemSameComponents(old, source)) {
                        tree.ornaments().remove(hook);
                        if (tree.hang(hook, source, player)) {
                            source.shrink(1);
                            giveBack(player, old);
                        } else {
                            tree.ornaments().put(hook, old);
                        }
                    }
                }
            }
            case FirStation.MOVE -> tree.move(data.getStringOr(FirStation.FROM, ""), hook, player);
            case FirStation.DECOR -> dress(tree, player, data);
            default -> {
            }
        }
        player.containerMenu.broadcastChanges();
    }

    /** A decoration added, changed or taken off, or a whole dress put on; anything out of range is brought into it. */
    private static void dress(FirTreeBlockEntity tree, Player player, CompoundTag data) {
        switch (data.getStringOr(FirStation.OP, "")) {
            case FirStation.ADD -> {
                Decor.Piece piece = Decor.Piece.load(data.getCompoundOrEmpty(FirStation.PIECE));
                if (piece != null) {
                    tree.dress(decor -> decor.add(piece), piece.kind(), true, player);
                }
            }
            case FirStation.SET -> {
                Decor.Piece piece = Decor.Piece.load(data.getCompoundOrEmpty(FirStation.PIECE));
                if (piece != null) {
                    tree.dress(decor -> decor.set(piece), piece.kind(), true, player);
                }
            }
            case FirStation.REMOVE -> {
                Decor.Piece piece = tree.decor().get(data.getIntOr(FirStation.PIECE_ID, 0));
                if (piece != null) {
                    tree.dress(decor -> decor.remove(piece.id()), piece.kind(), false, player);
                }
            }
            case FirStation.ALL -> {
                List<Decor.Piece> all = new ArrayList<>();
                for (CompoundTag entry : data.getListOrEmpty(FirStation.PIECES).compoundStream().toList()) {
                    Decor.Piece piece = Decor.Piece.load(entry);
                    if (piece != null) {
                        all.add(piece);
                    }
                }
                tree.dress(decor -> decor.setAll(all), null, !all.isEmpty(), player);
            }
            default -> {
            }
        }
    }

    private static void hang(FirTreeBlockEntity tree, Player player, String hook) {
        ItemStack source = selection(player);
        if (!source.isEmpty() && tree.hang(hook, source, player)) {
            source.shrink(1);
        }
    }

    /** What a click hangs: the stack on the cursor only; what the hand holds is there for the world and is never hung. */
    static ItemStack selection(Player player) {
        return player.containerMenu.getCarried();
    }

    private static void giveBack(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }
}
