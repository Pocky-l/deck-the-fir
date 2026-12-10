package com.pockyl.deck_the_fir.tree;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What the tree is dressed in besides its ornaments: string lights, tinsel, beads, tinsel rain and snow, added one by one at the
 * station's side panel. Each added decoration ({@link Piece}) is laid its own way, in its own colours, over a band of the tree's
 * tiers, and keeps its place round the trunk so two strings of lights never lie on each other. These are no items but the tree's
 * own settings, free. Saved on the block entity, kept on the item, sent to the clients in the update tag; every value coming from
 * a client is brought into range here.
 */
public final class Decor {
    public static final String TAG = "Decor";
    private static final String PIECES = "Pieces";
    /** Most colours one decoration cycles through. */
    public static final int MAX_COLORS = 4;
    /** Most decorations one tree wears: plenty for a full tree, few enough to draw every frame. */
    public static final int MAX_PIECES = 12;
    /** A band covers the crown from 0 (its lowest tier) to this (its top tier). */
    public static final int WHOLE = 100;
    /** Every colour the panel offers, 0xRRGGBB. */
    public static final int[] PALETTE = {
            0xD7262B, 0xF08A24, 0xF2C23A, 0xF7E65C, 0x2FA84F, 0x1FB39A, 0x4FD3F0, 0x2F5FE0,
            0x8A3FD6, 0xF06AB0, 0xFFE4B0, 0xE8F4FF, 0xC8CCD4, 0xC8743C, 0x8E1A3A, 0xB8F0C8,
    };
    /** Where tier {@code tier} of a crown of {@code tiers} lies on a band's scale: 0 the lowest, {@link #WHOLE} the top. */
    public static int tierShare(int tier, int tiers) {
        return tiers <= 1 ? 0 : Math.round(tier * (float) WHOLE / (tiers - 1));
    }

    public static final int RED = 0;
    public static final int GOLD = 2;
    public static final int GREEN = 4;
    public static final int BLUE = 7;
    public static final int WARM_WHITE = 10;
    public static final int SILVER = 12;

    /** The kinds, with how many styles, shapes and modes each has (1: no choice). */
    public enum Kind {
        /** Styles: spiral, swags, falling strands, a bulb on every limb end. Shapes: round, cone, tiny. Modes below. */
        LIGHTS("lights", 4, 3, 5, 0),
        /** Tinsel garland. Styles: spiral, swags. Amount: how thick. */
        GARLAND("garland", 2, 1, 1, 120),
        /** A string of beads. Styles: spiral, swags. Amount: how big the beads. */
        BEADS("beads", 2, 1, 1, 240),
        /** Tinsel rain hanging off the limbs. Styles: short, long. Amount: how thick it hangs. */
        RAIN("rain", 2, 1, 1, 60),
        /** Snow on the limbs. Amount: how much. One snow to a tree: two would lie in each other. */
        SNOW("snow", 1, 1, 1, 0);

        public final String id;
        public final int styles;
        public final int shapes;
        public final int modes;
        /** Where round the trunk (degrees) the kind's first line starts, so the kinds keep apart by themselves. */
        public final int phase;

        Kind(String id, int styles, int shapes, int modes, int phase) {
            this.id = id;
            this.styles = styles;
            this.shapes = shapes;
            this.modes = modes;
            this.phase = phase;
        }

        public static Kind byId(String id) {
            for (Kind kind : values()) {
                if (kind.id.equals(id)) {
                    return kind;
                }
            }
            return null;
        }

        /** Whether the player picks colours for it. */
        public boolean coloured() {
            return this != SNOW;
        }

        /** Whether a tree wears it once at most. */
        public boolean single() {
            return this == SNOW;
        }

        /** Whether it is a line laid round the tree, which keeps apart from the other lines by its turn. */
        public boolean line() {
            return this == LIGHTS || this == GARLAND || this == BEADS;
        }
    }

    public static final int SPIRAL = 0;
    public static final int SWAGS = 1;
    public static final int STRANDS = 2;
    public static final int TIPS = 3;
    public static final int ROUND = 0;
    public static final int CONE = 1;
    public static final int TINY = 2;
    public static final int STEADY = 0;
    public static final int TWINKLE = 1;
    public static final int CHASE = 2;
    public static final int BREATHE = 3;
    public static final int ALTERNATE = 4;

    /**
     * One decoration on the tree. {@code id} tells it from the others (the client that adds it picks it); {@code amount} 1 to 3;
     * {@code colors} indices into {@link #PALETTE}; {@code from} and {@code to} the band of tiers it covers, 0 to {@link #WHOLE};
     * {@code turn} where round the trunk its line starts, degrees.
     */
    public record Piece(int id, Kind kind, int style, int shape, int mode, int amount, int[] colors, int from, int to, int turn) {
        public Piece {
            colors = colors.clone();
        }

        /** The kind's own look over the whole tree: what a click on "add" puts on. */
        public static Piece fresh(Kind kind, int id, int turn) {
            return switch (kind) {
                case LIGHTS -> new Piece(id, kind, SPIRAL, ROUND, TWINKLE, 2, new int[] {WARM_WHITE}, 0, WHOLE, turn);
                case GARLAND -> new Piece(id, kind, SPIRAL, 0, 0, 2, new int[] {GOLD}, 0, WHOLE, turn);
                case BEADS -> new Piece(id, kind, SWAGS, 0, 0, 2, new int[] {RED, SILVER}, 0, WHOLE, turn);
                case RAIN -> new Piece(id, kind, 1, 0, 0, 2, new int[] {SILVER}, 0, WHOLE, turn);
                case SNOW -> new Piece(id, kind, 0, 0, 0, 2, new int[] {WARM_WHITE}, 0, WHOLE, turn);
            };
        }

        public Piece look(int style, int shape, int mode, int amount, int[] colors) {
            return new Piece(id, kind, style, shape, mode, amount, colors, from, to, turn);
        }

        public Piece band(int from, int to) {
            return new Piece(id, kind, style, shape, mode, amount, colors, from, to, turn);
        }

        public Piece withId(int id) {
            return new Piece(id, kind, style, shape, mode, amount, colors, from, to, turn);
        }

        public boolean whole() {
            return from <= 0 && to >= WHOLE;
        }

        /** Whether it lies where {@code other} lies: the same way, over the same band, from the same place round the trunk. */
        public boolean laidAs(Piece other) {
            return other != null && kind == other.kind && style == other.style && from == other.from && to == other.to && turn == other.turn
                    && (kind != Kind.LIGHTS || style != TIPS || amount == other.amount)
                    && (kind != Kind.RAIN && kind != Kind.SNOW || amount == other.amount);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Piece piece && id == piece.id && kind == piece.kind && style == piece.style && shape == piece.shape
                    && mode == piece.mode && amount == piece.amount && Arrays.equals(colors, piece.colors) && from == piece.from
                    && to == piece.to && turn == piece.turn;
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(colors) * 31 + id * 17 + kind.ordinal() + style * 3 + shape * 7 + mode * 11 + amount * 13
                    + from * 19 + to * 23 + turn * 29;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Id", id);
            tag.putString("Kind", kind.id);
            tag.putByte("Style", (byte) style);
            tag.putByte("Shape", (byte) shape);
            tag.putByte("Mode", (byte) mode);
            tag.putByte("Amount", (byte) amount);
            tag.putIntArray("Colors", colors);
            tag.putByte("From", (byte) from);
            tag.putByte("To", (byte) to);
            tag.putShort("Turn", (short) turn);
            return tag;
        }

        /** A decoration read from a tag, from the world or from a client, every value brought into range; null for an unknown kind. */
        public static Piece load(CompoundTag tag) {
            Kind kind = Kind.byId(tag.getString("Kind"));
            return kind == null ? null : load(kind, tag.getInt("Id"), tag, tag.contains("Turn") ? tag.getShort("Turn") : kind.phase);
        }

        private static Piece load(Kind kind, int id, CompoundTag tag, int turn) {
            Piece fallback = fresh(kind, id, turn);
            int[] read = tag.contains("Colors") ? tag.getIntArray("Colors") : fallback.colors;
            int[] colors = Arrays.stream(read).filter(c -> c >= 0 && c < PALETTE.length).distinct().limit(MAX_COLORS).toArray();
            if (colors.length == 0) {
                colors = fallback.colors;
            }
            int from = clamp(tag.contains("From") ? tag.getByte("From") : 0, WHOLE);
            int to = clamp(tag.contains("To") ? tag.getByte("To") : WHOLE, WHOLE);
            return new Piece(id, kind,
                    clamp(tag.contains("Style") ? tag.getByte("Style") : fallback.style, kind.styles - 1),
                    clamp(tag.contains("Shape") ? tag.getByte("Shape") : fallback.shape, kind.shapes - 1),
                    clamp(tag.contains("Mode") ? tag.getByte("Mode") : fallback.mode, kind.modes - 1),
                    Math.max(1, Math.min(3, tag.contains("Amount") ? tag.getByte("Amount") : fallback.amount)), colors,
                    Math.min(from, to), Math.max(from, to), Math.floorMod(turn, 360));
        }

        private static int clamp(int value, int max) {
            return Math.max(0, Math.min(max, value));
        }
    }

    private final List<Piece> pieces = new ArrayList<>();

    /** A new tree is bare: the dress is the player's own from the first string. */
    public Decor() {
    }

    /** Everything on the tree, in the order it was added. */
    public List<Piece> pieces() {
        return Collections.unmodifiableList(pieces);
    }

    public Piece get(int id) {
        for (Piece piece : pieces) {
            if (piece.id() == id) {
                return piece;
            }
        }
        return null;
    }

    /** Whether {@code piece} may be added: room left, its id free, and not a second of a kind a tree wears once. */
    public boolean canAdd(Piece piece) {
        return pieces.size() < MAX_PIECES && get(piece.id()) == null && (!piece.kind().single() || !has(piece.kind()));
    }

    public boolean canAdd(Kind kind) {
        return pieces.size() < MAX_PIECES && (!kind.single() || !has(kind));
    }

    /** Adds a decoration; false when it may not be. */
    public boolean add(Piece piece) {
        if (!canAdd(piece)) {
            return false;
        }
        pieces.add(piece);
        return true;
    }

    /** Changes a decoration, found by its id, its kind kept; false when there is none or nothing changed. */
    public boolean set(Piece piece) {
        for (int i = 0; i < pieces.size(); i++) {
            Piece before = pieces.get(i);
            if (before.id() == piece.id()) {
                if (before.kind() != piece.kind() || before.equals(piece)) {
                    return false;
                }
                pieces.set(i, piece);
                return true;
            }
        }
        return false;
    }

    public boolean remove(int id) {
        return pieces.removeIf(piece -> piece.id() == id);
    }

    /** Dresses the tree in {@code all} instead (a ready dress, a step back); false when it already wears exactly that. */
    public boolean setAll(List<Piece> all) {
        List<Piece> next = new ArrayList<>();
        Decor check = new Decor();
        for (Piece piece : all) {
            if (check.add(piece)) {
                next.add(piece);
            }
        }
        if (next.equals(pieces)) {
            return false;
        }
        pieces.clear();
        pieces.addAll(next);
        return true;
    }

    public boolean has(Kind kind) {
        return pieces.stream().anyMatch(piece -> piece.kind() == kind);
    }

    public boolean isBare() {
        return pieces.isEmpty();
    }

    /**
     * Where round the trunk a new decoration of {@code kind} starts: the kind's own place while it is free, else the place
     * furthest from every line already on the tree, so a second string of lights runs between the first one's turns.
     */
    public int freeTurn(Kind kind) {
        List<Integer> taken = new ArrayList<>();
        for (Piece piece : pieces) {
            if (piece.kind().line() == kind.line() && (kind.line() || piece.kind() == kind)) {
                taken.add(piece.turn());
            }
        }
        if (taken.isEmpty()) {
            return kind.phase;
        }
        int best = kind.phase;
        int bestGap = -1;
        for (int k = 0; k < 24; k++) {
            int turn = Math.floorMod(kind.phase + k * 15, 360);
            int gap = 360;
            for (int other : taken) {
                int d = Math.floorMod(turn - other, 360);
                gap = Math.min(gap, Math.min(d, 360 - d));
            }
            if (gap > bestGap) {
                bestGap = gap;
                best = turn;
            }
        }
        return best;
    }

    /** The block light string lights give: the brightest string, a little more for every other one. */
    public int light() {
        int best = 0;
        int strings = 0;
        for (Piece piece : pieces) {
            if (piece.kind() == Kind.LIGHTS) {
                best = Math.max(best, 6 + piece.amount() * 2);
                strings++;
            }
        }
        return strings == 0 ? 0 : Math.min(14, best + Math.min(2, strings - 1));
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (Piece piece : pieces) {
            list.add(piece.save());
        }
        tag.put(PIECES, list);
        return tag;
    }

    /**
     * Reads the decorations. A tag from before they were added one by one (a compound per kind, each switched on or off) becomes
     * one decoration over the whole tree for each kind that was on, so an old tree keeps its dress.
     */
    public void load(CompoundTag tag) {
        pieces.clear();
        if (tag.contains(PIECES, Tag.TAG_LIST)) {
            for (Tag entry : tag.getList(PIECES, Tag.TAG_COMPOUND)) {
                Piece piece = Piece.load((CompoundTag) entry);
                if (piece != null) {
                    add(piece);
                }
            }
            return;
        }
        int id = 1;
        for (Kind kind : Kind.values()) {
            if (tag.contains(kind.id, Tag.TAG_COMPOUND) && tag.getCompound(kind.id).getBoolean("On")) {
                add(Piece.load(kind, id++, tag.getCompound(kind.id), kind.phase));
            }
        }
    }

    public Decor copy() {
        Decor copy = new Decor();
        copy.pieces.addAll(pieces);
        return copy;
    }
}
