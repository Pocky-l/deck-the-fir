package com.pockyl.deck_the_fir.station;

import net.minecraft.resources.ResourceLocation;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.tree.FirSize;
import com.pockyl.deck_the_fir.tree.FirTreeBlock;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.station.StationType;

/**
 * Decorating the fir: a right click on any of its blocks takes the camera round the tree, and the player hangs things
 * on its hooks, takes them off and moves them. The ornaments live on the tree's block entity, not in Diegesis slots: the
 * station only carries the player's clicks ({@link FirLogic}). Each size of tree is a station of its own, all alike but for
 * the scene: the camera stands by how tall the tree is.
 */
public final class FirStation {
    public static final ResourceLocation ID = DeckTheFir.id("fir_tree");
    /** Actions the client sends, each with the hook ({@link #HOOK}) it is about. */
    public static final String HANG = "hang";
    public static final String TAKE = "take";
    public static final String SWAP = "swap";
    /** Moves the ornament of {@link #FROM} to {@link #HOOK}. */
    public static final String MOVE = "move";
    /**
     * Dresses the tree: data {@link #OP} {@link #ADD} or {@link #SET} with the decoration in {@link #PIECE} (as
     * {@code Decor.Piece} saves it), {@link #REMOVE} with its {@link #PIECE_ID}, or {@link #ALL} with the whole dress in {@link #PIECES}.
     */
    public static final String DECOR = "decor";
    public static final String HOOK = "hook";
    public static final String FROM = "from";
    public static final String OP = "op";
    public static final String ADD = "add";
    public static final String SET = "set";
    public static final String REMOVE = "remove";
    public static final String ALL = "all";
    public static final String PIECE = "piece";
    public static final String PIECES = "pieces";
    public static final String PIECE_ID = "id";

    private FirStation() {
    }

    /** The station of a tree of {@code size}. */
    public static ResourceLocation id(FirSize size) {
        return size == FirSize.MEDIUM ? ID : DeckTheFir.id(ID.getPath() + "_" + size.blocks);
    }

    public static void register() {
        for (FirSize size : FirSize.values()) {
            StationType type = Diegesis.station(id(size))
                    .block(() -> ModContent.FIR_TREE)
                    .when(state -> FirTreeBlock.size(state) == size)
                    .anchor((level, pos, state) -> FirTreeBlock.base(pos, state))
                    // Bone meal and shears tend the tree instead.
                    .openWhen((player, pos, state) -> !FirTreeBlock.tends(player.getMainHandItem())
                            && StationType.OpenCondition.DEFAULT.test(player, pos, state))
                    .logic(FirLogic::new)
                    // To the stand block, from eyes that may look at the top of a tall one.
                    .reach(Math.max(6.0, 3.0 + size.blocks))
                    .build();
            Diegesis.register(type);
        }
    }
}
