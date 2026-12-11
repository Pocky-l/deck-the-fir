package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.gametest.FirTests;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * {@link FirTests} on Fabric. They run when the game starts with {@code -Dfabric-api.gametest} ({@code :fabric:runGameTest}), and
 * only then are they there: the functions are registered here and the tests themselves come from the built-in data pack
 * {@code resourcepacks/gametests} (one file each, its time limit there), which exists for that run alone. Fabric's own
 * {@code @GameTest} cannot be read outside development on Minecraft 1.21.11: its default rotation names an enum constant by its
 * development name.
 */
public final class FabricFirTests implements ModInitializer {
    /** Fabric API's switch for the game test server. */
    private static final String ENABLED = "fabric-api.gametest";

    @Override
    public void onInitialize() {
        if (System.getProperty(ENABLED) == null) {
            return;
        }
        tests().forEach((name, test) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, DeckTheFir.id(name), test));
        FabricLoader.getInstance().getModContainer(DeckTheFir.MOD_ID).ifPresent(mod ->
                ResourceLoader.registerBuiltinPack(DeckTheFir.id("gametests"), mod, PackActivationType.ALWAYS_ENABLED));
    }

    /** Each test by its name, the name of its file in the data pack. */
    private static Map<String, Consumer<GameTestHelper>> tests() {
        Map<String, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        tests.put("mod_loads", FirTests::modLoads);
        tests.put("tree_stands_three_high", FirTests::treeStandsThreeHigh);
        tests.put("trees_grow_their_own_way", FirTests::treesGrowTheirOwnWay);
        tests.put("dressed_by_settings", FirTests::dressedBySettings);
        tests.put("old_dress_read", FirTests::oldDressRead);
        tests.put("one_item_per_hook", FirTests::oneItemPerHook);
        tests.put("drop_keeps_ornaments", FirTests::dropKeepsOrnaments);
        tests.put("light_follows_lights", FirTests::lightFollowsLights);
        tests.put("hang_from_cursor_and_take_back", FirTests::hangFromCursorAndTakeBack);
        tests.put("cursor_only_and_swap", FirTests::cursorOnlyAndSwap);
        tests.put("move_to_free_hook", FirTests::moveToFreeHook);
        tests.put("clients_see_the_same_list", FirTests::clientsSeeTheSameList);
        tests.put("old_trees_stay", FirTests::oldTreesStay);
        tests.put("every_size_stands", FirTests::everySizeStands);
        tests.put("needs_its_room", FirTests::needsItsRoom);
        tests.put("grows_and_is_cut", FirTests::growsAndIsCut);
        return tests;
    }
}
