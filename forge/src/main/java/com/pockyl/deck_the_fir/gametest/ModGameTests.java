package com.pockyl.deck_the_fir.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import com.pockyl.deck_the_fir.DeckTheFir;

/** {@link FirTests} on Forge. */
@GameTestHolder(DeckTheFir.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModGameTests {
    private ModGameTests() {
    }

    @GameTest(template = "empty")
    public static void modLoads(GameTestHelper helper) {
        FirTests.modLoads(helper);
    }
}
