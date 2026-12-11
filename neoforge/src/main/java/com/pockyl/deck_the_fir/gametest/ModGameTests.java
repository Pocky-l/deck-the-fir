package com.pockyl.deck_the_fir.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.pockyl.deck_the_fir.DeckTheFir;

/** {@link FirTests} on NeoForge. */
@GameTestHolder(DeckTheFir.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModGameTests {
    private ModGameTests() {
    }

    @GameTest(template = "empty")
    public static void modLoads(GameTestHelper helper) {
        FirTests.modLoads(helper);
    }

    @GameTest(template = "empty")
    public static void treeStandsThreeHigh(GameTestHelper helper) {
        FirTests.treeStandsThreeHigh(helper);
    }

    @GameTest(template = "empty")
    public static void treesGrowTheirOwnWay(GameTestHelper helper) {
        FirTests.treesGrowTheirOwnWay(helper);
    }

    @GameTest(template = "empty")
    public static void dressedBySettings(GameTestHelper helper) {
        FirTests.dressedBySettings(helper);
    }

    @GameTest(template = "empty")
    public static void oldDressRead(GameTestHelper helper) {
        FirTests.oldDressRead(helper);
    }

    @GameTest(template = "empty")
    public static void oneItemPerHook(GameTestHelper helper) {
        FirTests.oneItemPerHook(helper);
    }

    @GameTest(template = "empty")
    public static void dropKeepsOrnaments(GameTestHelper helper) {
        FirTests.dropKeepsOrnaments(helper);
    }

    @GameTest(template = "empty")
    public static void lightFollowsLights(GameTestHelper helper) {
        FirTests.lightFollowsLights(helper);
    }

    @GameTest(template = "empty")
    public static void hangFromCursorAndTakeBack(GameTestHelper helper) {
        FirTests.hangFromCursorAndTakeBack(helper);
    }

    @GameTest(template = "empty")
    public static void cursorOnlyAndSwap(GameTestHelper helper) {
        FirTests.cursorOnlyAndSwap(helper);
    }

    @GameTest(template = "empty")
    public static void moveToFreeHook(GameTestHelper helper) {
        FirTests.moveToFreeHook(helper);
    }

    @GameTest(template = "empty")
    public static void clientsSeeTheSameList(GameTestHelper helper) {
        FirTests.clientsSeeTheSameList(helper);
    }

    @GameTest(template = "empty")
    public static void oldTreesStay(GameTestHelper helper) {
        FirTests.oldTreesStay(helper);
    }

    @GameTest(template = "empty")
    public static void everySizeStands(GameTestHelper helper) {
        FirTests.everySizeStands(helper);
    }

    @GameTest(template = "empty")
    public static void needsItsRoom(GameTestHelper helper) {
        FirTests.needsItsRoom(helper);
    }

    @GameTest(template = "empty")
    public static void growsAndIsCut(GameTestHelper helper) {
        FirTests.growsAndIsCut(helper);
    }
}
