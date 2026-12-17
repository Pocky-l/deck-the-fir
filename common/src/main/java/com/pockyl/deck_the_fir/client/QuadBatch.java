package com.pockyl.deck_the_fir.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import com.pockyl.deck_the_fir.DeckTheFir;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Hands a tree's quads to the game. Sodium and Embeddium take finished vertices many at a time, several times faster than one
 * by one when a shader pack is on (the game's own short way is closed then); without them every vertex goes in by itself.
 *
 * <p>Between {@link #model} or {@link #glow} and {@link #end} no other buffer may be asked for: the vertices held here belong
 * to the one that was. Render thread only.
 */
final class QuadBatch {
    /** Vertices handed over at once, whole quads of them; a block of these fits on the small stack some buffers copy through. */
    private static final int MOST = 512;
    /** Bytes of a vertex in the game's entity format, and in its position and colour format. */
    private static final int MODEL_BYTES = 36;
    private static final int GLOW_BYTES = 16;

    /** {@code (VertexConsumer) -> writer}, null for a buffer that takes vertices one by one only; null without Sodium. */
    private static final MethodHandle WRITER;
    /** {@code (writer, stack, address, count)}, for either format. */
    private static final MethodHandle PUSH_MODEL;
    private static final MethodHandle PUSH_GLOW;
    private static final long BLOCK;

    static {
        MethodHandle writer = null;
        MethodHandle model = null;
        MethodHandle glow = null;
        try {
            String api = "net.caffeinemc.mods.sodium.api.vertex.";
            Class<?> type = Class.forName(api + "buffer.VertexBufferWriter");
            Class<?> format = Class.forName(api + "format.VertexFormatDescription");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodHandle push = lookup.findVirtual(type, "push",
                    MethodType.methodType(void.class, MemoryStack.class, long.class, int.class, format));
            model = pushing(push, Class.forName(api + "format.common.ModelVertex"), MODEL_BYTES);
            glow = pushing(push, Class.forName(api + "format.common.ColorVertex"), GLOW_BYTES);
            if (model != null && glow != null) {
                writer = lookup.findStatic(type, "tryOf", MethodType.methodType(type, VertexConsumer.class))
                        .asType(MethodType.methodType(Object.class, VertexConsumer.class));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // No Sodium, or one with another API: vertex by vertex.
        }
        WRITER = writer;
        PUSH_MODEL = model;
        PUSH_GLOW = glow;
        BLOCK = writer == null ? 0L : MemoryUtil.nmemAllocChecked((long) MOST * MODEL_BYTES);
    }

    private static MethodHandle pushing(MethodHandle push, Class<?> vertex, int bytes) throws ReflectiveOperationException {
        if (vertex.getField("STRIDE").getInt(null) != bytes) {
            return null;
        }
        return MethodHandles.insertArguments(push, 4, vertex.getField("FORMAT").get(null))
                .asType(MethodType.methodType(void.class, Object.class, MemoryStack.class, long.class, int.class));
    }

    private static boolean failed;
    private static VertexConsumer consumer;
    /** Where the buffer takes blocks; null for vertex by vertex. */
    private static Object writer;
    private static boolean glowing;
    /** A shader pack's own short way lights every quad by the way it really faces; so do the blocks then. */
    private static boolean trueNormals;
    private static int count;
    private static long next;
    private static float normalX;
    private static float normalY;
    private static float normalZ;
    private static int normal;

    private QuadBatch() {
    }

    /** Begins textured quads (the entity format) into {@code buffer}. */
    static void model(VertexConsumer buffer) {
        begin(buffer);
        glowing = false;
        trueNormals = writer != null && ShaderPass.inUse();
    }

    /** Begins glowing quads (position and colour) into {@code buffer}. */
    static void glow(VertexConsumer buffer) {
        begin(buffer);
        glowing = true;
        trueNormals = false;
    }

    /**
     * Begins textured quads, as {@link #vertex} takes them, into a buffer of another format than the entity format (a beacon
     * beam's): handed over vertex by vertex, which suits any format.
     */
    static void anyFormat(VertexConsumer buffer) {
        begin(buffer);
        writer = null;
        glowing = false;
        trueNormals = false;
    }

    private static void begin(VertexConsumer buffer) {
        consumer = buffer;
        count = 0;
        next = BLOCK;
        writer = null;
        if (WRITER != null && !failed) {
            try {
                writer = (Object) WRITER.invokeExact(buffer);
            } catch (Throwable e) {
                fail(e);
            }
        }
    }

    /** Hands over what is still held. */
    static void end() {
        flush();
        consumer = null;
        writer = null;
    }

    private static void flush() {
        int held = count;
        count = 0;
        next = BLOCK;
        if (held == 0 || writer == null) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            if (glowing) {
                PUSH_GLOW.invokeExact(writer, stack, BLOCK, held);
            } else {
                PUSH_MODEL.invokeExact(writer, stack, BLOCK, held);
            }
        } catch (Throwable e) {
            fail(e);
        }
    }

    private static void fail(Throwable e) {
        DeckTheFir.LOGGER.warn("Drawing the trees vertex by vertex: the fast way failed", e);
        failed = true;
        writer = null;
    }

    /** The normal of the vertices that follow. */
    static void normal(Vector3f to) {
        normalX = to.x;
        normalY = to.y;
        normalZ = to.z;
        normal = pack(to.x, to.y, to.z);
    }

    /** A textured vertex; {@code colour} as {@link #colour}. */
    static void vertex(float x, float y, float z, int colour, float u, float v, int light) {
        if (writer == null) {
            consumer.vertex(x, y, z, (colour & 0xFF) / 255.0F, (colour >> 8 & 0xFF) / 255.0F, (colour >> 16 & 0xFF) / 255.0F, 1.0F, u, v,
                    OverlayTexture.NO_OVERLAY, light, normalX, normalY, normalZ);
            return;
        }
        long at = next;
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4L, y);
        MemoryUtil.memPutFloat(at + 8L, z);
        MemoryUtil.memPutInt(at + 12L, colour);
        MemoryUtil.memPutFloat(at + 16L, u);
        MemoryUtil.memPutFloat(at + 20L, v);
        MemoryUtil.memPutInt(at + 24L, OverlayTexture.NO_OVERLAY);
        MemoryUtil.memPutInt(at + 28L, light);
        MemoryUtil.memPutInt(at + 32L, normal);
        next = at + MODEL_BYTES;
        if ((++count & 3) == 0) {
            if (trueNormals) {
                trueNormal(next - 4L * MODEL_BYTES);
            }
            if (count == MOST) {
                flush();
            }
        }
    }

    /** A vertex of a glow; {@code colour} as {@link #colour}, with its alpha. */
    static void glowVertex(float x, float y, float z, int colour) {
        if (writer == null) {
            consumer.vertex(x, y, z).color(colour & 0xFF, colour >> 8 & 0xFF, colour >> 16 & 0xFF, colour >>> 24).endVertex();
            return;
        }
        long at = next;
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4L, y);
        MemoryUtil.memPutFloat(at + 8L, z);
        MemoryUtil.memPutInt(at + 12L, colour);
        next = at + GLOW_BYTES;
        if (++count == MOST) {
            flush();
        }
    }

    /** Gives the quad at {@code at} the normal of its own plane, from its diagonals. */
    private static void trueNormal(long at) {
        float ax = MemoryUtil.memGetFloat(at + 2 * MODEL_BYTES) - MemoryUtil.memGetFloat(at);
        float ay = MemoryUtil.memGetFloat(at + 2 * MODEL_BYTES + 4L) - MemoryUtil.memGetFloat(at + 4L);
        float az = MemoryUtil.memGetFloat(at + 2 * MODEL_BYTES + 8L) - MemoryUtil.memGetFloat(at + 8L);
        float bx = MemoryUtil.memGetFloat(at + 3 * MODEL_BYTES) - MemoryUtil.memGetFloat(at + MODEL_BYTES);
        float by = MemoryUtil.memGetFloat(at + 3 * MODEL_BYTES + 4L) - MemoryUtil.memGetFloat(at + MODEL_BYTES + 4L);
        float bz = MemoryUtil.memGetFloat(at + 3 * MODEL_BYTES + 8L) - MemoryUtil.memGetFloat(at + MODEL_BYTES + 8L);
        float x = ay * bz - az * by;
        float y = az * bx - ax * bz;
        float z = ax * by - ay * bx;
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-12F) {
            return;
        }
        int packed = pack(x / length, y / length, z / length);
        for (int i = 0; i < 4; i++) {
            MemoryUtil.memPutInt(at + (long) i * MODEL_BYTES + 32L, packed);
        }
    }

    private static int pack(float x, float y, float z) {
        return part(x) | part(y) << 8 | part(z) << 16;
    }

    private static int part(float n) {
        return (int) (Math.max(-1.0F, Math.min(1.0F, n)) * 127.0F) & 0xFF;
    }

    /** An opaque {@code rgb} at {@code bright} of its brightness, as the vertices take it. */
    static int colour(int rgb, float bright) {
        int r = Math.min(255, (int) ((rgb >> 16 & 0xFF) * bright));
        int g = Math.min(255, (int) ((rgb >> 8 & 0xFF) * bright));
        int b = Math.min(255, (int) ((rgb & 0xFF) * bright));
        return r | g << 8 | b << 16 | 0xFF000000;
    }

    /** {@code rgb} with {@code alpha} (0 to 1), as a glow's vertices take it. */
    static int glowColour(int rgb, float alpha) {
        return (rgb >> 16 & 0xFF) | (rgb & 0xFF00) | (rgb & 0xFF) << 16 | (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F) << 24;
    }

    /**
     * Whether the eye is at the origin of what is drawn now, as in the world's own picture: sides turned away from it may
     * then be left out. Not so on a shadow map or in an interface, which show things in parallel.
     */
    static boolean fromEye() {
        Matrix4f view = RenderSystem.getModelViewMatrix();
        return RenderSystem.getProjectionMatrix().m33() == 0.0F && Math.abs(view.m30()) + Math.abs(view.m31()) + Math.abs(view.m32()) < 1.0E-3F
                && !ShaderPass.shadow();
    }
}
