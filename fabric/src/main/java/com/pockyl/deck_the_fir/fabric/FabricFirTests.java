package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import com.pockyl.deck_the_fir.gametest.FirTests;

/** {@link FirTests} on Fabric: they run when the game starts with {@code -Dfabric-api.gametest}. */
public final class FabricFirTests implements FabricGameTest {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void modLoads(GameTestHelper helper) {
        FirTests.modLoads(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void treeStandsThreeHigh(GameTestHelper helper) {
        FirTests.treeStandsThreeHigh(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void treesGrowTheirOwnWay(GameTestHelper helper) {
        FirTests.treesGrowTheirOwnWay(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void dressedBySettings(GameTestHelper helper) {
        FirTests.dressedBySettings(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void oldDressRead(GameTestHelper helper) {
        FirTests.oldDressRead(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void oneItemPerHook(GameTestHelper helper) {
        FirTests.oneItemPerHook(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void dropKeepsOrnaments(GameTestHelper helper) {
        FirTests.dropKeepsOrnaments(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void lightFollowsLights(GameTestHelper helper) {
        FirTests.lightFollowsLights(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void hangFromCursorAndTakeBack(GameTestHelper helper) {
        FirTests.hangFromCursorAndTakeBack(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void cursorOnlyAndSwap(GameTestHelper helper) {
        FirTests.cursorOnlyAndSwap(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void moveToFreeHook(GameTestHelper helper) {
        FirTests.moveToFreeHook(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void clientsSeeTheSameList(GameTestHelper helper) {
        FirTests.clientsSeeTheSameList(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void oldTreesStay(GameTestHelper helper) {
        FirTests.oldTreesStay(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void everySizeStands(GameTestHelper helper) {
        FirTests.everySizeStands(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void needsItsRoom(GameTestHelper helper) {
        FirTests.needsItsRoom(helper);
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void growsAndIsCut(GameTestHelper helper) {
        FirTests.growsAndIsCut(helper);
    }
}
