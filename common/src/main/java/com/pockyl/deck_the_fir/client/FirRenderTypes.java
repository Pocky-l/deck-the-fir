package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

import java.util.List;

/** The tree's own render types. */
final class FirRenderTypes extends RenderType {
    /**
     * A soft glow: drawn as the game draws lightning (colour by vertex, added onto what is behind), but writing no depth.
     * Lightning's own type writes it, and a shader pack then draws no sky behind the glow's clear edge: a dark disc.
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
