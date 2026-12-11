package com.pockyl.deck_the_fir.fabric;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import com.pockyl.deck_the_fir.gametest.FirTests;

/** {@link FirTests} on Fabric. They run when the game starts with {@code -Dfabric-api.gametest} ({@code :fabric:runGameTest}). */
public final class FabricFirTests {
    @GameTest(maxTicks = 100)
    public void modLoads(GameTestHelper helper) {
        FirTests.modLoads(helper);
    }

    @GameTest(maxTicks = 100)
    public void treeStandsThreeHigh(GameTestHelper helper) {
        FirTests.treeStandsThreeHigh(helper);
    }

    @GameTest(maxTicks = 100)
    public void treesGrowTheirOwnWay(GameTestHelper helper) {
        FirTests.treesGrowTheirOwnWay(helper);
    }

    @GameTest(maxTicks = 100)
    public void dressedBySettings(GameTestHelper helper) {
        FirTests.dressedBySettings(helper);
    }

    @GameTest(maxTicks = 100)
    public void oldDressRead(GameTestHelper helper) {
        FirTests.oldDressRead(helper);
    }

    @GameTest(maxTicks = 100)
    public void oneItemPerHook(GameTestHelper helper) {
        FirTests.oneItemPerHook(helper);
    }

    @GameTest(maxTicks = 100)
    public void dropKeepsOrnaments(GameTestHelper helper) {
        FirTests.dropKeepsOrnaments(helper);
    }

    // The server runs its ticks as fast as it can and the light engine beside it: a hundred can pass before the light is there.
    @GameTest(maxTicks = 600)
    public void lightFollowsLights(GameTestHelper helper) {
        FirTests.lightFollowsLights(helper);
    }

    @GameTest(maxTicks = 100)
    public void hangFromCursorAndTakeBack(GameTestHelper helper) {
        FirTests.hangFromCursorAndTakeBack(helper);
    }

    @GameTest(maxTicks = 100)
    public void cursorOnlyAndSwap(GameTestHelper helper) {
        FirTests.cursorOnlyAndSwap(helper);
    }

    @GameTest(maxTicks = 100)
    public void moveToFreeHook(GameTestHelper helper) {
        FirTests.moveToFreeHook(helper);
    }

    @GameTest(maxTicks = 100)
    public void clientsSeeTheSameList(GameTestHelper helper) {
        FirTests.clientsSeeTheSameList(helper);
    }

    @GameTest(maxTicks = 100)
    public void oldTreesStay(GameTestHelper helper) {
        FirTests.oldTreesStay(helper);
    }

    @GameTest(maxTicks = 100)
    public void everySizeStands(GameTestHelper helper) {
        FirTests.everySizeStands(helper);
    }

    @GameTest(maxTicks = 100)
    public void needsItsRoom(GameTestHelper helper) {
        FirTests.needsItsRoom(helper);
    }

    @GameTest(maxTicks = 100)
    public void growsAndIsCut(GameTestHelper helper) {
        FirTests.growsAndIsCut(helper);
    }
}
