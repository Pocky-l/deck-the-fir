package com.pockyl.deck_the_fir.station;

import net.minecraft.resources.ResourceLocation;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.registry.ModContent;
import com.pockyl.deck_the_fir.tree.FirTreeBlock;
import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.station.StationType;

/**
 * Decorating the fir: a right click on any of its three blocks takes the camera round the tree, and the player hangs things
 * on its hooks, takes them off and moves them. The ornaments live on the tree's block entity, not in Diegesis slots: the
 * station only carries the player's clicks ({@link FirLogic}).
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

    public static void register() {
        StationType type = Diegesis.station(ID)
                .block(() -> ModContent.FIR_TREE)
                .anchor((level, pos, state) -> FirTreeBlock.base(pos, state))
                .logic(FirLogic::new)
                .reach(6.0)
                .build();
        Diegesis.register(type);
    }
}
