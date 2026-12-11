package com.pockyl.deck_the_fir.tree;

import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity.Change;

/**
 * What the client does when a tree changes or is hit: set by the client's setup, nothing on a server. Lets the common block
 * entity reach the client's animation without naming a client class.
 */
public interface TreeEvents {
    TreeEvents NONE = new TreeEvents() {
    };

    /** An ornament was hung, taken or moved; {@code before} is what hung there just before. */
    default void changed(FirTreeBlockEntity tree, Ornaments before, Change change) {
    }

    /** The player {@code by} (entity id, or -1) dressed the tree: {@code kind} was put on ({@code on}), taken off or changed; null kind: the whole dress. */
    default void dressed(FirTreeBlockEntity tree, Decor.Kind kind, boolean on, int by) {
    }

    /** The tree has grown a size taller, or was cut back to a shorter one. */
    default void resized(FirTreeBlockEntity tree) {
    }

    /** The tree was hit. */
    default void shaken(FirTreeBlockEntity tree, int strength) {
    }

    static TreeEvents get() {
        return Holder.events;
    }

    static void set(TreeEvents events) {
        Holder.events = events;
    }

    /** Where the one instance lives. */
    final class Holder {
        private static TreeEvents events = NONE;

        private Holder() {
        }
    }
}
