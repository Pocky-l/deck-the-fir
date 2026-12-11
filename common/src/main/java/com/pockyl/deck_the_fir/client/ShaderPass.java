package com.pockyl.deck_the_fir.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * What a shader pack is doing (Iris, Oculus). It draws every tree once more for its shadow map, seen from the sun, where
 * only the needles and what hangs on them is large enough to leave a shadow.
 */
final class ShaderPass {
    private static final MethodHandle SHADOW = find("isRenderingShadowPass");
    private static final MethodHandle IN_USE = find("isShaderPackInUse");

    private ShaderPass() {
    }

    /** Whether the shadow map is being drawn right now. */
    static boolean shadow() {
        return ask(SHADOW);
    }

    /** Whether a shader pack draws the world. */
    static boolean inUse() {
        return ask(IN_USE);
    }

    private static boolean ask(MethodHandle question) {
        if (question == null) {
            return false;
        }
        try {
            return (boolean) question.invokeExact();
        } catch (Throwable e) {
            return false;
        }
    }

    private static MethodHandle find(String name) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi", false, ShaderPass.class.getClassLoader());
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodHandle instance = lookup.findStatic(api, "getInstance", MethodType.methodType(api));
            MethodHandle method = lookup.findVirtual(api, name, MethodType.methodType(boolean.class));
            return MethodHandles.foldArguments(method, instance);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
