package com.pockyl.deck_the_fir.registry;

import net.minecraft.sounds.SoundEvent;

import com.pockyl.deck_the_fir.DeckTheFir;

import java.util.LinkedHashMap;
import java.util.Map;

/** Every sound of the tree, heard by everyone near. Vanilla sounds stand behind them for now (sounds.json). */
public final class ModSounds {
    private static final Map<String, SoundEvent> ALL = new LinkedHashMap<>();

    /** The tree is set up in its stand. */
    public static final SoundEvent TREE_PLACE = of("tree_place");
    /** The tree is taken down. */
    public static final SoundEvent TREE_BREAK = of("tree_break");
    /** The tree is hit. */
    public static final SoundEvent TREE_HIT = of("tree_hit");
    /** Needles brush against something: a branch dips, someone walks through. */
    public static final SoundEvent RUSTLE = of("rustle");
    /** An ornament is hung on a hook. */
    public static final SoundEvent HANG = of("hang");
    /** An ornament is taken off. */
    public static final SoundEvent TAKE = of("take");
    /** A glassy or crystal ornament rings as its branch moves. */
    public static final SoundEvent CHIME = of("chime");
    /** A bell hung on the tree rings. */
    public static final SoundEvent BELL = of("bell");
    /** The free hook under the cursor shows itself. */
    public static final SoundEvent HOOK = of("hook");
    /** Every hook is taken: a sparkle runs up to the top. */
    public static final SoundEvent DECORATED = of("decorated");
    /** The star on the top lights up. */
    public static final SoundEvent STAR = of("star");

    private ModSounds() {
    }

    private static SoundEvent of(String name) {
        SoundEvent event = SoundEvent.createVariableRangeEvent(DeckTheFir.id(name));
        ALL.put(name, event);
        return event;
    }

    static void register(ModContent.Sink<SoundEvent> sink) {
        ALL.forEach(sink::register);
    }
}
