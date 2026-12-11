package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import com.pockyl.diegesis.api.client.SceneBuffers;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Buffers for drawing a tree in the world: since Minecraft 1.21.9 a block entity's look is submitted while the frame is gathered
 * and drawn after it, so what is written here is kept per render type and handed over as pieces of custom geometry
 * ({@link #submitTo}). The vertices stand where the pose put them already.
 */
final class SubmittedBuffers implements SceneBuffers {
    private final Map<RenderType, Recorder> recorders = new LinkedHashMap<>();

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return recorders.computeIfAbsent(type, key -> Recorder.take());
    }

    /** Hands every type's vertices to {@code collector}: what is see-through after everything solid, the glows last. */
    void submitTo(SubmitNodeCollector collector) {
        recorders.forEach((type, recorder) -> {
            if (recorder.count > 0) {
                boolean glow = type == FirRenderTypes.GLOW || type == FirRenderTypes.GLOW_BOTH;
                int order = glow ? 2 : type.pipeline().getColorTargetStates().getFirst().blendFunction().isPresent() ? 1 : 0;
                collector.order(order).submitCustomGeometry(new PoseStack(), type, (pose, buffer) -> recorder.replay(type, buffer));
            }
        });
    }

    /** The vertices of one render type, packed. What the type's format has no use for is passed on all the same: the game drops it. */
    private static final class Recorder implements VertexConsumer {
        private static final int STRIDE = 11;

        /** Recorders drawn already, to write into again: a full tree fills one with thousands of vertices every frame. */
        private static final ArrayDeque<Recorder> DRAWN = new ArrayDeque<>();
        private static final int KEPT = 24;

        private int[] data = new int[STRIDE * 256];
        private int count;
        private boolean drawn;

        static Recorder take() {
            Recorder recorder = DRAWN.isEmpty() ? new Recorder() : DRAWN.pop();
            recorder.count = 0;
            recorder.drawn = false;
            return recorder;
        }

        /** Draws what was written. The frame's submits are all made before any is drawn, so it is written into again only after. */
        void replay(RenderType type, VertexConsumer buffer) {
            if (!drawn && DRAWN.size() < KEPT) {
                drawn = true;
                DRAWN.push(this);
            }
            VertexFormat format = type.format();
            if (type.primitiveTopology() == PrimitiveTopology.QUADS && format == DefaultVertexFormat.ENTITY) {
                QuadBatch.model(buffer);
                for (int at = 0; at < count * STRIDE; at += STRIDE) {
                    QuadBatch.normal(f(at + 8), f(at + 9), f(at + 10));
                    QuadBatch.vertex(f(at), f(at + 1), f(at + 2), QuadBatch.swapped(data[at + 3]), f(at + 4), f(at + 5), data[at + 6], data[at + 7]);
                }
                QuadBatch.end();
                return;
            }
            if (type.primitiveTopology() == PrimitiveTopology.QUADS && format == DefaultVertexFormat.POSITION_COLOR) {
                QuadBatch.glow(buffer);
                for (int at = 0; at < count * STRIDE; at += STRIDE) {
                    QuadBatch.glowVertex(f(at), f(at + 1), f(at + 2), QuadBatch.swapped(data[at + 3]));
                }
                QuadBatch.end();
                return;
            }
            for (int at = 0; at < count * STRIDE; at += STRIDE) {
                buffer.addVertex(f(at), f(at + 1), f(at + 2), data[at + 3], f(at + 4), f(at + 5), data[at + 6], data[at + 7], f(at + 8),
                        f(at + 9), f(at + 10));
            }
        }

        private float f(int at) {
            return Float.intBitsToFloat(data[at]);
        }

        private void set(int offset, float value) {
            data[(count - 1) * STRIDE + offset] = Float.floatToRawIntBits(value);
        }

        private void set(int offset, int value) {
            data[(count - 1) * STRIDE + offset] = value;
        }

        @Override
        public void addVertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            addVertex(x, y, z);
            int at = (count - 1) * STRIDE;
            data[at + 3] = argb;
            data[at + 4] = Float.floatToRawIntBits(u);
            data[at + 5] = Float.floatToRawIntBits(v);
            data[at + 6] = overlay;
            data[at + 7] = light;
            data[at + 8] = Float.floatToRawIntBits(nx);
            data[at + 9] = Float.floatToRawIntBits(ny);
            data[at + 10] = Float.floatToRawIntBits(nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if ((count + 1) * STRIDE > data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            count++;
            set(0, x);
            set(1, y);
            set(2, z);
            set(3, -1);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return setColor(alpha << 24 | red << 16 | green << 8 | blue);
        }

        @Override
        public VertexConsumer setColor(int argb) {
            set(3, argb);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            set(4, u);
            set(5, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            set(6, u & 0xFFFF | v << 16);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            set(7, u & 0xFFFF | v << 16);
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            set(8, x);
            set(9, y);
            set(10, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
