package com.pockyl.deck_the_fir.gametest;

import net.minecraft.gametest.framework.GameTestHelper;

/** The mod's game tests, shared by both loaders; each loader lists them in its own holder. */
public final class FirTests {
    private FirTests() {
    }

    public static void modLoads(GameTestHelper helper) {
        helper.succeed();
    }
}
