package com.pockyl.deck_the_fir.gametest;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.registries.DeferredRegister;

import com.pockyl.deck_the_fir.DeckTheFir;

import java.util.List;
import java.util.function.Consumer;

/**
 * {@link FirTests} on NeoForge. Tests are registry entries since Minecraft 1.21.5: each is a function and a test instance on the
 * mod's empty structure, named in snake case.
 */
public final class ModGameTests {
    private static final int TIMEOUT = 100;
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION,
            DeckTheFir.MOD_ID);

    private record Test(String name, Consumer<GameTestHelper> function) {
    }

    private static final List<Test> TESTS = List.of(
            new Test("mod_loads", FirTests::modLoads),
            new Test("tree_stands_three_high", FirTests::treeStandsThreeHigh),
            new Test("trees_grow_their_own_way", FirTests::treesGrowTheirOwnWay),
            new Test("dressed_by_settings", FirTests::dressedBySettings),
            new Test("old_dress_read", FirTests::oldDressRead),
            new Test("one_item_per_hook", FirTests::oneItemPerHook),
            new Test("drop_keeps_ornaments", FirTests::dropKeepsOrnaments),
            new Test("light_follows_lights", FirTests::lightFollowsLights),
            new Test("hang_from_cursor_and_take_back", FirTests::hangFromCursorAndTakeBack),
            new Test("cursor_only_and_swap", FirTests::cursorOnlyAndSwap),
            new Test("move_to_free_hook", FirTests::moveToFreeHook),
            new Test("clients_see_the_same_list", FirTests::clientsSeeTheSameList),
            new Test("old_trees_stay", FirTests::oldTreesStay),
            new Test("every_size_stands", FirTests::everySizeStands),
            new Test("needs_its_room", FirTests::needsItsRoom),
            new Test("grows_and_is_cut", FirTests::growsAndIsCut));

    private ModGameTests() {
    }

    /** Registers the tests when the game test framework is on (the game test server and dev runs that enable it). */
    public static void register(IEventBus modBus) {
        if (!GameTestHooks.isGametestEnabled()) {
            return;
        }
        for (Test test : TESTS) {
            FUNCTIONS.register(test.name(), test::function);
        }
        FUNCTIONS.register(modBus);
        modBus.addListener(ModGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(DeckTheFir.id("default"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        for (Test test : TESTS) {
            Identifier id = DeckTheFir.id(test.name());
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, Level.OVERWORLD, DeckTheFir.id("empty"),
                    TIMEOUT, 0, true, Rotation.NONE, false, 1, 1, false, 0);
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }
}
