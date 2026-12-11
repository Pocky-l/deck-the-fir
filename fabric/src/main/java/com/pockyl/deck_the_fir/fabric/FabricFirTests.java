package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import com.pockyl.deck_the_fir.gametest.FirTests;

/** {@link FirTests} on Fabric: they run when the game starts with {@code -Dfabric-api.gametest}. */
public final class FabricFirTests {
    @GameTest
    public void modLoads(GameTestHelper helper) {
        FirTests.modLoads(helper);
    }

    @GameTest
    public void treeStandsThreeHigh(GameTestHelper helper) {
        FirTests.treeStandsThreeHigh(helper);
    }

    @GameTest
    public void treesGrowTheirOwnWay(GameTestHelper helper) {
        FirTests.treesGrowTheirOwnWay(helper);
    }

    @GameTest
    public void dressedBySettings(GameTestHelper helper) {
        FirTests.dressedBySettings(helper);
    }

    @GameTest
    public void oldDressRead(GameTestHelper helper) {
        FirTests.oldDressRead(helper);
    }

    @GameTest
    public void oneItemPerHook(GameTestHelper helper) {
        FirTests.oneItemPerHook(helper);
    }

    @GameTest
    public void dropKeepsOrnaments(GameTestHelper helper) {
        FirTests.dropKeepsOrnaments(helper);
    }

    @GameTest
    public void lightFollowsLights(GameTestHelper helper) {
        FirTests.lightFollowsLights(helper);
    }

    @GameTest
    public void hangFromCursorAndTakeBack(GameTestHelper helper) {
        FirTests.hangFromCursorAndTakeBack(helper);
    }

    @GameTest
    public void cursorOnlyAndSwap(GameTestHelper helper) {
        FirTests.cursorOnlyAndSwap(helper);
    }

    @GameTest
    public void moveToFreeHook(GameTestHelper helper) {
        FirTests.moveToFreeHook(helper);
    }

    @GameTest
    public void clientsSeeTheSameList(GameTestHelper helper) {
        FirTests.clientsSeeTheSameList(helper);
    }

    @GameTest
    public void oldTreesStay(GameTestHelper helper) {
        FirTests.oldTreesStay(helper);
    }

    @GameTest
    public void everySizeStands(GameTestHelper helper) {
        FirTests.everySizeStands(helper);
    }

    @GameTest
    public void needsItsRoom(GameTestHelper helper) {
        FirTests.needsItsRoom(helper);
    }

    @GameTest
    public void growsAndIsCut(GameTestHelper helper) {
        FirTests.growsAndIsCut(helper);
    }
}
