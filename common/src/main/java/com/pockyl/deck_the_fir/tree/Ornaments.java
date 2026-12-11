package com.pockyl.deck_the_fir.tree;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What hangs on a tree: one item on each taken hook, by the hook's id. Saved on the block entity and kept on the item. */
public final class Ornaments {
    public static final String TAG = "Ornaments";

    /** An ornament as it is saved: its hook and itself. One that cannot be read is left out, the others stay. */
    private record Hung(String hook, ItemStack item) {
        static final Codec<Hung> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("Hook").forGetter(Hung::hook),
                ItemStack.CODEC.fieldOf("Item").forGetter(Hung::item)).apply(instance, Hung::new));
    }

    private final Map<String, ItemStack> byHook = new LinkedHashMap<>();
    private final Map<String, ItemStack> view = Collections.unmodifiableMap(byHook);

    public ItemStack get(String hook) {
        return byHook.getOrDefault(hook, ItemStack.EMPTY);
    }

    public boolean has(String hook) {
        return byHook.containsKey(hook);
    }

    /** Hangs a single item on a free hook. */
    public void put(String hook, ItemStack stack) {
        ItemStack one = stack.copy();
        one.setCount(1);
        byHook.put(hook, one);
    }

    public ItemStack remove(String hook) {
        ItemStack removed = byHook.remove(hook);
        return removed == null ? ItemStack.EMPTY : removed;
    }

    public int count() {
        return byHook.size();
    }

    public boolean isEmpty() {
        return byHook.isEmpty();
    }

    /** Hook id to its ornament, in the order they were hung; a live view, never changed through it. */
    public Map<String, ItemStack> all() {
        return view;
    }

    /** Every hook of the tree is taken, the top included. */
    public boolean isFull(FirModel model) {
        for (FirModel.Hook hook : model.hooks()) {
            if (!byHook.containsKey(hook.id())) {
                return false;
            }
        }
        return true;
    }

    /** The block light the tree gives off: none bare, more with each light hung on it, a light on the top counting double. */
    public int light() {
        float glow = 0.0F;
        for (Map.Entry<String, ItemStack> entry : byHook.entrySet()) {
            float own = OrnamentKind.glow(entry.getValue()) / 15.0F;
            glow += entry.getKey().equals("top") ? own * 2.0F : own;
        }
        return Math.min(14, Math.round(glow * 2.5F));
    }

    /** Takes over what hangs on another tree, as it is. */
    void copyFrom(Ornaments other) {
        byHook.clear();
        byHook.putAll(other.byHook);
    }

    public void save(ValueOutput output) {
        ValueOutput.TypedOutputList<Hung> list = output.list(TAG, Hung.CODEC);
        byHook.forEach((hook, stack) -> list.add(new Hung(hook, stack)));
    }

    /** Reads what hangs on {@code model}'s hooks; what hung on a hook it does not have moves to a free one. */
    public void load(ValueInput input, FirModel model) {
        byHook.clear();
        List<ItemStack> homeless = new ArrayList<>();
        for (Hung hung : input.listOrEmpty(TAG, Hung.CODEC)) {
            String hook = hung.hook();
            ItemStack stack = hung.item();
            if (stack.isEmpty()) {
                continue;
            }
            if (model.hook(hook) != null && !byHook.containsKey(hook)) {
                byHook.put(hook, stack);
            } else {
                homeless.add(stack);
            }
        }
        // A hook a newer model no longer has: its ornament moves to a free one rather than being lost.
        for (FirModel.Hook hook : model.hooks()) {
            if (homeless.isEmpty()) {
                break;
            }
            if (!byHook.containsKey(hook.id())) {
                byHook.put(hook.id(), homeless.remove(0));
            }
        }
        for (int i = 0; i < homeless.size(); i++) {
            byHook.put("lost_" + i, homeless.get(i));
        }
    }

    /**
     * The tree they hang on has changed its shape from {@code before} to {@code after}: each moves to the free hook nearest where
     * it hung (as high up the crown, on the same side of it), the one on the top stays on the top. Returns those there is no hook
     * for any more, which hang there no longer.
     */
    List<ItemStack> refit(FirModel before, FirModel after) {
        Map<String, ItemStack> hung = new LinkedHashMap<>(byHook);
        Map<String, Vector3f> from = places(before);
        Map<String, Vector3f> free = places(after);
        byHook.clear();
        ItemStack top = hung.remove("top");
        if (top != null) {
            byHook.put("top", top);
        }
        List<ItemStack> fallen = new ArrayList<>();
        hung.forEach((hook, stack) -> {
            Vector3f at = from.get(hook);
            String nearest = null;
            float best = Float.MAX_VALUE;
            for (Map.Entry<String, Vector3f> place : free.entrySet()) {
                float far = at == null ? 0.0F : place.getValue().distanceSquared(at);
                if (far < best) {
                    best = far;
                    nearest = place.getKey();
                }
            }
            if (nearest == null) {
                fallen.add(stack);
            } else {
                free.remove(nearest);
                byHook.put(nearest, stack);
            }
        });
        return fallen;
    }

    /** Where the hooks of the crown are, the top left out: across it 1 at its widest, up it 0 at the lowest and 2 at the top. */
    private static Map<String, Vector3f> places(FirModel model) {
        FirPose rest = new FirPose(model);
        Map<String, Vector3f> places = new LinkedHashMap<>();
        float low = Float.MAX_VALUE;
        float high = 0.0F;
        float wide = 1.0F;
        for (FirModel.Hook hook : model.hooks()) {
            Vector3f at = rest.hook(hook, new Vector3f());
            high = Math.max(high, at.y);
            if (!hook.isTop()) {
                low = Math.min(low, at.y);
                wide = Math.max(wide, (float) Math.hypot(at.x, at.z));
                places.put(hook.id(), at);
            }
        }
        for (Vector3f at : places.values()) {
            at.set(at.x / wide, (at.y - low) / Math.max(1.0F, high - low) * 2.0F, at.z / wide);
        }
        return places;
    }

    /** How many ornaments a saved tree holds, read from an item's tag without building them. */
    public static int countIn(CompoundTag blockEntityTag) {
        return blockEntityTag == null ? 0 : blockEntityTag.getListOrEmpty(TAG).size();
    }
}
