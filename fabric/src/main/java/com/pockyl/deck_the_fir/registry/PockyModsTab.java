package com.pockyl.deck_the_fir.registry;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The shared "Pocky Mods" creative tab on Fabric. Every mod of the author ships this same class: the first one to load
 * registers the tab, the others find it already registered, and each adds its own items. No common library is needed.
 * Keep this file identical across Fabric mods; the Forge twin does the same through Forge's events.
 */
public final class PockyModsTab {
    @SuppressWarnings("removal")
    public static final ResourceLocation ID = new ResourceLocation("pockymods", "pocky_mods");
    public static final ResourceKey<CreativeModeTab> KEY = ResourceKey.create(Registries.CREATIVE_MODE_TAB, ID);

    private PockyModsTab() {
    }

    /**
     * @param icon  icon used if this mod is the one registering the tab
     * @param items adds this mod's items to the tab
     */
    public static void register(Supplier<ItemStack> icon, Consumer<CreativeModeTab.Output> items) {
        if (!BuiltInRegistries.CREATIVE_MODE_TAB.containsKey(ID)) {
            Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ID, FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.pockymods.pocky_mods"))
                    .icon(icon)
                    .build());
        }
        ItemGroupEvents.modifyEntriesEvent(KEY).register(items::accept);
    }
}
