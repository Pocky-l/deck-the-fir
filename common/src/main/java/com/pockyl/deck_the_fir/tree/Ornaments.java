package com.pockyl.deck_the_fir.tree;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** What hangs on a tree: one item on each taken hook, by the hook's id. Saved on the block entity and kept on the item. */
public final class Ornaments {
    public static final String TAG = "Ornaments";
    private static final String HOOK = "Hook";
    private static final String ITEM = "Item";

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

    public ListTag save(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        byHook.forEach((hook, stack) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString(HOOK, hook);
            entry.put(ITEM, stack.save(registries));
            list.add(entry);
        });
        return list;
    }

    /** Reads what hangs on {@code model}'s hooks; what hung on a hook it does not have moves to a free one. */
    public void load(ListTag list, FirModel model, HolderLookup.Provider registries) {
        byHook.clear();
        java.util.List<ItemStack> homeless = new java.util.ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String hook = entry.getString(HOOK);
            ItemStack stack = ItemStack.parseOptional(registries, entry.getCompound(ITEM));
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

    /** How many ornaments a saved tree holds, read from an item's tag without building them. */
    public static int countIn(CompoundTag blockEntityTag) {
        return blockEntityTag == null ? 0 : blockEntityTag.getList(TAG, Tag.TAG_COMPOUND).size();
    }
}
