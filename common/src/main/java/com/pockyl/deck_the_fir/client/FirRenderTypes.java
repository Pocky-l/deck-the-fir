package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.mixin.RenderTypeAccessor;

import java.lang.reflect.Method;

/**
 * The tree's own render types.
 *
 * <p>Under a shader pack nothing soft and see-through of the tree's own light is drawn: a pack draws whatever a block entity
 * hands it with this type as one of its solid surfaces (Photon and Bliss without blending: a disc, white or black), lit by the
 * sun (BSL, MakeUp: a milky haze by day), or not at all (Complementary). What gives light there is drawn as the game draws a
 * beacon's beam ({@code RenderTypes.beaconBeam}, solid), the one way every pack lights a block entity's part as giving light of
 * its own, and the pack's own bloom makes its glow.
 */
final class FirRenderTypes {
    /**
     * A soft glow: drawn as the game draws lightning (colour by vertex, added onto what is behind), but writing no depth.
     * Lightning's own type writes it, and a shader pack then draws no sky behind the glow's clear edge: a dark disc. Only
     * without a shader pack (see above).
     */
    static final RenderType GLOW = glow("glow", true);
    /** {@link #GLOW} seen from both sides: the small glows of string lights, turned to the camera by hand. */
    static final RenderType GLOW_BOTH = glow("glow_both", false);

    private FirRenderTypes() {
    }

    private static RenderType glow(String name, boolean culled) {
        RenderPipeline pipeline = RenderPipeline.builder()
                .withLocation(DeckTheFir.id("pipeline/" + name))
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withVertexShader("core/rendertype_lightning")
                .withFragmentShader("core/rendertype_lightning")
                .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withCull(culled)
                // Minecraft 26.x keeps depth reversed: nearer is greater.
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                .build();
        asLightning(pipeline);
        return RenderTypeAccessor.deck_the_fir$create("deck_the_fir_" + name, RenderSetup.builder(pipeline).sortOnUpload().createRenderSetup());
    }

    /** Under a shader pack (Iris) a pipeline it does not know is drawn by a program of another kind: this one is lightning's. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void asLightning(RenderPipeline pipeline) {
        try {
            ClassLoader loader = FirRenderTypes.class.getClassLoader();
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi", true, loader);
            Class<?> program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram", true, loader);
            Method assign = api.getMethod("assignPipeline", RenderPipeline.class, program);
            assign.invoke(api.getMethod("getInstance").invoke(null), pipeline, Enum.valueOf((Class) program, "LIGHTNING"));
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException e) {
            // No Iris, or one without that program: drawn as it is.
        }
    }
}
