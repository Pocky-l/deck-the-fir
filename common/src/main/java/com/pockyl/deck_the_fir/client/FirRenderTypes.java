package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

import java.util.List;

/**
 * The tree's own render types.
 *
 * <p>Under a shader pack nothing soft and see-through of the tree's own light is drawn: a pack draws whatever a block entity
 * hands it with this type as one of its solid surfaces (Photon and Bliss without blending: a disc, white or black), lit by the
 * sun (BSL, MakeUp: a milky haze by day), or not at all (Complementary). What gives light there is drawn as the game draws a
 * beacon's beam ({@code RenderType.beaconBeam}, solid), the one way every pack lights a block entity's part as giving light of
 * its own, and the pack's own bloom makes its glow.
 */
final class FirRenderTypes extends RenderType {
    /**
     * A soft glow: drawn as the game draws lightning (colour by vertex, added onto what is behind), but writing no depth.
     * Lightning's own type writes it, and a shader pack then draws no sky behind the glow's clear edge: a dark disc. Only
     * without a shader pack (see above).
     */
    static final RenderType GLOW = of("deck_the_fir_glow", List.of(RENDERTYPE_LIGHTNING_SHADER, LIGHTNING_TRANSPARENCY, CULL,
            LEQUAL_DEPTH_TEST, COLOR_WRITE));
    /** {@link #GLOW} seen from both sides: the small glows of string lights, turned to the camera by hand. */
    static final RenderType GLOW_BOTH = of("deck_the_fir_glow_both", List.of(RENDERTYPE_LIGHTNING_SHADER, LIGHTNING_TRANSPARENCY, NO_CULL,
            LEQUAL_DEPTH_TEST, COLOR_WRITE));

    private FirRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean crumbling, boolean sort,
            Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, crumbling, sort, setup, clear);
    }

    /** A render type from state shards, built without {@code RenderType.create} (not public in plain Minecraft). */
    private static RenderType of(String name, List<RenderStateShard> shards) {
        return new FirRenderTypes(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, true,
                () -> shards.forEach(RenderStateShard::setupRenderState), () -> shards.forEach(RenderStateShard::clearRenderState));
    }
}
