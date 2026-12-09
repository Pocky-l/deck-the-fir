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
}
