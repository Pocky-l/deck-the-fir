package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.system.MemoryStack;

import com.pockyl.deck_the_fir.tree.Decor;
import com.pockyl.deck_the_fir.tree.FirModel;
import com.pockyl.deck_the_fir.tree.FirTreeBlockEntity;
import com.pockyl.diegesis.api.client.ScreenOverlay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * The tree's dressing box: a ribbon at the right edge of the screen that, clicked, slides out a panel to dress the tree. The
 * player adds what they want, one thing after another: a string of lights, another in other colours, tinsel round the top,
 * beads lower down. Under the ready dresses a row of "add" buttons, one per kind; below it the list of what the tree wears,
 * each with its picture in its colours and where on the tree it lies. A click on one opens it: how it is laid, the bulbs and how
 * they play, how much, the colours, and a little fir to pick the tiers it covers. Every change shows on the tree at once and can
 * be stepped back. No words: each button draws what it does, its name shows only under the cursor.
 */
final class DecorPanel implements ScreenOverlay {
    private static final int WIDTH = 120;
    private static final int MARGIN = 6;
    private static final int PAD = 4;
    private static final int HANDLE_W = 13;
    private static final int HANDLE_H = 44;
    /** The red ribbon across the panel's top, with the ready dresses on it. */
    private static final int HEADER = 16;
    /** The row of "add" buttons under it. */
    private static final int ADD_ROW = 22;
    private static final int ROW = 18;
    private static final int CHIP_H = 14;
    private static final int SWATCH = 9;
    private static final int BAND_W = 22;
    private static final float SLIDE_SECONDS = 0.2F;
    private static final int HISTORY = 30;

    private static final int BACK = 0xF2102A1C;
    private static final int BACK_EDGE = 0xFF0B140F;
    private static final int GOLD = 0xFFD8B25A;
    private static final int GOLD_DIM = 0xFF8A6E34;
    private static final int RIBBON = 0xFFB3242C;
    private static final int RIBBON_DARK = 0xFF7A161C;
    private static final int NEEDLES = 0xFF2E6B3A;
    private static final int NEEDLES_DARK = 0xFF1C4626;
    private static final int SNOW = 0xFFF6FAFF;

    /** Remembered until the game closes: the panel was left open. */
    private static boolean open;

    /** A whole dress in one click: what it puts on, and three colours for its picture. */
    private record Preset(String id, int[] look, List<Decor.Piece> pieces) {
        boolean worn(Decor decor) {
            List<Decor.Piece> have = decor.pieces();
            if (have.size() != pieces.size()) {
                return false;
            }
            for (int i = 0; i < pieces.size(); i++) {
                if (!sameLook(have.get(i), pieces.get(i))) {
                    return false;
                }
            }
            return true;
        }
    }

    private static boolean sameLook(Decor.Piece a, Decor.Piece b) {
        return a.kind() == b.kind() && a.style() == b.style() && a.shape() == b.shape() && a.mode() == b.mode() && a.amount() == b.amount()
                && Arrays.equals(a.colors(), b.colors()) && a.from() == b.from() && a.to() == b.to();
    }

    /** A decoration of a ready dress, over the band {@code from} to {@code to}; its id and turn are given as it goes on. */
    private static Decor.Piece wear(Decor.Kind kind, int style, int shape, int mode, int amount, int from, int to, int... colours) {
        return new Decor.Piece(0, kind, style, shape, mode, amount, colours, from, to, 0);
    }

    private static final int W = Decor.WHOLE;

    /** Ready dresses whose colours go together; the last one takes everything off. */
    private static final List<Preset> PRESETS = List.of(
            new Preset("classic", new int[] {Decor.RED, Decor.GOLD, Decor.WARM_WHITE}, List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SPIRAL, Decor.ROUND, Decor.TWINKLE, 2, 0, W, Decor.WARM_WHITE),
                    wear(Decor.Kind.GARLAND, Decor.SPIRAL, 0, 0, 2, 0, W, Decor.GOLD),
                    wear(Decor.Kind.BEADS, Decor.SWAGS, 0, 0, 2, 0, W, Decor.RED))),
            new Preset("nordic", new int[] {Decor.WARM_WHITE, Decor.SILVER, 11}, List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SPIRAL, Decor.TINY, Decor.TWINKLE, 3, 0, W, Decor.WARM_WHITE),
                    wear(Decor.Kind.BEADS, Decor.SWAGS, 0, 0, 1, 0, W, Decor.SILVER, 11),
                    wear(Decor.Kind.RAIN, 1, 0, 0, 1, 0, W, Decor.SILVER),
                    wear(Decor.Kind.SNOW, 0, 0, 0, 2, 0, W, Decor.WARM_WHITE))),
            new Preset("candy", new int[] {Decor.RED, 11, Decor.RED}, List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SWAGS, Decor.ROUND, Decor.ALTERNATE, 2, 0, W, Decor.RED, 11),
                    wear(Decor.Kind.GARLAND, Decor.SPIRAL, 0, 0, 2, 0, W, Decor.RED, 11))),
            new Preset("victorian", new int[] {Decor.GOLD, 14, Decor.WARM_WHITE}, List.of(
                    wear(Decor.Kind.LIGHTS, Decor.TIPS, Decor.CONE, Decor.TWINKLE, 2, 0, W, Decor.WARM_WHITE),
                    wear(Decor.Kind.GARLAND, Decor.SWAGS, 0, 0, 2, 0, W, Decor.GOLD),
                    wear(Decor.Kind.BEADS, Decor.SPIRAL, 0, 0, 2, 0, W, 14, Decor.GOLD))),
            new Preset("rainbow", new int[] {Decor.RED, Decor.GREEN, Decor.BLUE}, List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SPIRAL, Decor.ROUND, Decor.CHASE, 3, 0, W, Decor.RED, Decor.GOLD, Decor.GREEN, Decor.BLUE),
                    wear(Decor.Kind.GARLAND, Decor.SPIRAL, 0, 0, 1, 0, W, 8, 6, 9),
                    wear(Decor.Kind.BEADS, Decor.SWAGS, 0, 0, 2, 0, W, 3, 5))),
            new Preset("bare", new int[0], List.of()));

    /**
     * The colours a second, third... decoration of a kind comes in, so two strings read apart the moment they are added; the
     * first one comes in the kind's own (see {@link Decor.Piece#fresh}).
     */
    private static final int[][][] NEXT_COLOURS = {
            {{Decor.RED, Decor.GOLD, Decor.GREEN, Decor.BLUE}, {11}, {Decor.GOLD}, {9, 6}},
            {{Decor.SILVER}, {Decor.RED}, {Decor.GREEN, Decor.GOLD}},
            {{Decor.GOLD}, {Decor.BLUE, Decor.SILVER}, {14}},
            {{Decor.GOLD}, {6}, {Decor.RED}},
            {{Decor.WARM_WHITE}},
    };

    private record Hit(int x0, int y0, int x1, int y1, Runnable action, Component name) {
        boolean contains(double x, double y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    private final Supplier<FirTreeBlockEntity> tree;
    private final Decorating owner;
    private float slide;
    private long last;
    private final List<Hit> hits = new ArrayList<>();
    private Hit hovered;
    /** The decoration opened for changing, by id; 0 for none. */
    private int expanded;
    /** How far the list is scrolled, pixels, and whether to bring the end into view on the next frame (just added). */
    private float scroll;
    private boolean toEnd;
    private int listTop;
    private int listBottom;
    /** The decoration the cursor is over in the list, drawn lit up on the tree; 0 for none. */
    private int pointed;
    /** The band being dragged on the little fir: whose, which edge (true: the top), and the fir's place on the screen. */
    private int bandPiece;
    private boolean bandTop;
    private int bandY0;
    private int bandY1;
    /** The dress before each change, newest first, while the station is open: a step back puts it on again. */
    private final Deque<List<Decor.Piece>> history = new ArrayDeque<>();

    DecorPanel(Supplier<FirTreeBlockEntity> tree, Decorating owner) {
        this.tree = tree;
        this.owner = owner;
        this.slide = open ? 1.0F : 0.0F;
    }

    @Override
    public boolean beside() {
        return true;
    }

    @Override
    public boolean contains(double mouseX, double mouseY) {
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                return true;
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.getWindow().getGuiScaledWidth();
        int left = width - Math.round(WIDTH * slide);
        return slide > 0.02F && mouseX >= left && mouseY >= MARGIN && mouseY < minecraft.getWindow().getGuiScaledHeight() - MARGIN;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY) && hit.action() != null) {
                hit.action().run();
                return true;
            }
        }
        return true;
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double amount) {
        scroll -= (float) amount * ROW;
    }

    @Override
    public void onClosed() {
        DecorDraw.highlight = 0;
    }

    // --- Changes ----------------------------------------------------------------------------------------------------------

    private void remember(FirTreeBlockEntity at) {
        history.push(new ArrayList<>(at.decor().pieces()));
        while (history.size() > HISTORY) {
            history.removeLast();
        }
    }

    private void add(FirTreeBlockEntity at, Decor.Kind kind) {
        Decor decor = at.decor();
        if (!decor.canAdd(kind)) {
            click(0.6F);
            return;
        }
        Decor.Piece piece = Decor.Piece.fresh(kind, newId(decor), decor.freeTurn(kind));
        long same = decor.pieces().stream().filter(p -> p.kind() == kind).count();
        if (same > 0) {
            int[][] next = NEXT_COLOURS[kind.ordinal()];
            piece = piece.look(piece.style(), piece.shape(), piece.mode(), piece.amount(), next[(int) ((same - 1) % next.length)]);
        }
        remember(at);
        owner.addPiece(piece);
        expanded = piece.id();
        toEnd = true;
        click(1.5F);
    }

    private void change(FirTreeBlockEntity at, Decor.Piece piece) {
        remember(at);
        owner.setPiece(piece);
        click(1.2F);
    }

    private void takeOff(FirTreeBlockEntity at, Decor.Piece piece) {
        remember(at);
        owner.removePiece(piece);
        if (expanded == piece.id()) {
            expanded = 0;
        }
        click(0.8F);
    }

    /** Puts a ready dress on instead of what the tree wears; the step back brings the old one again. */
    private void dressAll(FirTreeBlockEntity at, Preset preset) {
        Decor scratch = new Decor();
        List<Decor.Piece> next = new ArrayList<>();
        for (Decor.Piece look : preset.pieces()) {
            Decor.Piece piece = new Decor.Piece(newId(at.decor(), next), look.kind(), look.style(), look.shape(), look.mode(), look.amount(),
                    look.colors(), look.from(), look.to(), scratch.freeTurn(look.kind()));
            scratch.add(piece);
            next.add(piece);
        }
        remember(at);
        owner.dressAll(next);
        expanded = 0;
        scroll = 0.0F;
        click(1.5F);
    }

    private void stepBack(FirTreeBlockEntity at) {
        if (history.isEmpty()) {
            click(0.6F);
            return;
        }
        List<Decor.Piece> before = history.pop();
        owner.dressAll(before);
        if (before.stream().noneMatch(p -> p.id() == expanded)) {
            expanded = 0;
        }
        click(1.0F);
    }

    private static int newId(Decor decor, List<Decor.Piece> also) {
        while (true) {
            int id = ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
            if (decor.get(id) == null && also.stream().noneMatch(p -> p.id() == id)) {
                return id;
            }
        }
    }

    private static int newId(Decor decor) {
        return newId(decor, List.of());
    }

    private void toggle() {
        open = !open;
        click(open ? 1.3F : 1.0F);
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_HIT, pitch, 0.35F));
    }

    // --- Drawing ----------------------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1.0E9F);
        last = now;
        float time = now / 1.0E9F % 10000.0F;
        slide = open ? Math.min(1.0F, slide + dt / SLIDE_SECONDS) : Math.max(0.0F, slide - dt / SLIDE_SECONDS);
        float eased = 1.0F - (1.0F - slide) * (1.0F - slide) * (1.0F - slide);
        hits.clear();
        pointed = 0;
        FirTreeBlockEntity at = tree.get();
        if (at == null) {
            DecorDraw.highlight = 0;
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int left = width - Math.round(WIDTH * eased);

        drawHandle(graphics, left, height, mouseX, mouseY, at);
        if (eased > 0.01F) {
            graphics.fill(left, MARGIN, width, height - MARGIN, BACK);
            // A thin gold frame, as on a card of greetings.
            graphics.fill(left, MARGIN, left + 1, height - MARGIN, GOLD);
            graphics.fill(left + 1, MARGIN, width, MARGIN + 1, GOLD);
            graphics.fill(left + 1, height - MARGIN - 1, width, height - MARGIN, GOLD);
            graphics.fill(width - 1, MARGIN + 1, width, height - MARGIN - 1, GOLD_DIM);
            drawPresets(graphics, at, left + 1, MARGIN + 1, WIDTH - 2, mouseX, mouseY);
            int y = MARGIN + 1 + HEADER;
            drawAdders(graphics, at, left + PAD, y + 3, WIDTH - PAD * 2, mouseX, mouseY, time);
            listTop = y + ADD_ROW + 1;
            listBottom = height - MARGIN - 2;
            graphics.fill(left + PAD, listTop - 1, width - PAD, listTop, GOLD_DIM);
            drawList(graphics, at, left + PAD, WIDTH - PAD * 2, mouseX, mouseY, time);
        }
        dragBand(at, mouseY);
        hovered = null;
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                hovered = hit;
            }
        }
        DecorDraw.highlight = eased > 0.5F ? pointed : 0;
        if (hovered != null && hovered.name() != null && bandPiece == 0) {
            drawName(graphics, hovered.name(), Math.min(left, width - 2) - 4, mouseY);
        }
    }

    /** The red ribbon across the top, the ready dresses on it as baubles, and the bare tree. */
    private void drawPresets(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int x, int y, int w, int mouseX, int mouseY) {
        graphics.fill(x, y, x + w, y + HEADER, RIBBON);
        graphics.fill(x, y + 1, x + w, y + 2, GOLD_DIM);
        graphics.fill(x, y + HEADER - 2, x + w, y + HEADER - 1, GOLD_DIM);
        graphics.fill(x, y + HEADER - 1, x + w, y + HEADER, RIBBON_DARK);
        int pitch = 19;
        int cx = x + (w - PRESETS.size() * pitch) / 2 + 1;
        for (Preset preset : PRESETS) {
            boolean worn = preset.worn(at.decor());
            int px = cx;
            int py = y + 3;
            boolean over = mouseX >= px && mouseX < px + 17 && mouseY >= py && mouseY < py + 10;
            if (worn) {
                graphics.fill(px - 1, py - 1, px + 18, py + 11, GOLD);
            }
            graphics.fill(px, py, px + 17, py + 10, worn ? 0xFF5A1015 : over ? 0xFF8E1C23 : RIBBON_DARK);
            if (preset.look().length == 0) {
                // The bare tree: a little fir with nothing on.
                for (int r = 0; r < 8; r++) {
                    int half = Math.max(1, (r + 2) / 2);
                    graphics.fill(px + 8 - half, py + 1 + r, px + 9 + half, py + 2 + r, r % 3 == 2 ? NEEDLES_DARK : NEEDLES);
                }
            } else {
                for (int i = 0; i < 3; i++) {
                    ball(graphics, px + 3 + i * 5 + 1, py + 5, 2, 0xFF000000 | Decor.PALETTE[preset.look()[i]]);
                }
            }
            hits.add(new Hit(px, py, px + 17, py + 10, () -> dressAll(at, preset),
                    Component.translatable("deck_the_fir.decor.preset." + preset.id())));
            cx += pitch;
        }
    }

    /** One button per kind that adds a new one of it, and the step back at the end of the row. */
    private void drawAdders(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int x, int y, int w, int mouseX, int mouseY, float time) {
        Decor decor = at.decor();
        int bw = 18;
        int pitch = 20;
        boolean bare = decor.isBare();
        for (Decor.Kind kind : Decor.Kind.values()) {
            int bx = x + kind.ordinal() * pitch;
            boolean can = decor.canAdd(kind);
            boolean over = mouseX >= bx && mouseX < bx + bw && mouseY >= y && mouseY < y + 16;
            // While the tree is bare a glint runs along the buttons: this is where dressing starts.
            float glint = bare ? Math.max(0.0F, 1.0F - Math.abs((time * 1.4F) % 3.0F - kind.ordinal() * 0.35F) * 3.0F) : 0.0F;
            graphics.fill(bx, y, bx + bw, y + 16, !can ? 0xFF141C17 : over ? 0xFF2C4A35 : 0xFF1B2E22);
            graphics.fill(bx, y, bx + bw, y + 1, over && can ? GOLD : glint > 0.0F ? blend(GOLD_DIM, GOLD, glint) : 0x30FFFFFF);
            Decor.Piece look = Decor.Piece.fresh(kind, 0, 0);
            if (decor.has(kind) && !kind.single()) {
                int[][] next = NEXT_COLOURS[kind.ordinal()];
                long same = decor.pieces().stream().filter(p -> p.kind() == kind).count();
                look = look.look(look.style(), look.shape(), look.mode(), look.amount(), next[(int) ((same - 1) % next.length)]);
            }
            kindIcon(graphics, kind, look, bx + 1, y + 2, time, can ? 1.0F : 0.4F);
            // A gold plus in the corner: a click adds one.
            int plus = can ? (over ? 0xFFFFE9A8 : GOLD) : GOLD_DIM;
            graphics.fill(bx + bw - 6, y + 2, bx + bw - 1, y + 3, plus);
            graphics.fill(bx + bw - 4, y, bx + bw - 3, y + 5, plus);
            String name = can ? "deck_the_fir.decor.add." + kind.id
                    : decor.pieces().size() >= Decor.MAX_PIECES ? "deck_the_fir.decor.add.full" : "deck_the_fir.decor.add." + kind.id + ".on";
            hits.add(new Hit(bx, y, bx + bw, y + 16, () -> add(at, kind), Component.translatable(name)));
        }
        // The step back: an arrow turning back on itself.
        int ux = x + w - 13;
        boolean can = !history.isEmpty();
        boolean over = mouseX >= ux && mouseX < ux + 13 && mouseY >= y && mouseY < y + 16;
        graphics.fill(ux, y, ux + 13, y + 16, over && can ? 0xFF2C4A35 : 0xFF17261D);
        int arrow = can ? (over ? 0xFFFFE9A8 : GOLD) : 0xFF4A5A50;
        graphics.fill(ux + 4, y + 4, ux + 10, y + 5, arrow);
        graphics.fill(ux + 10, y + 5, ux + 11, y + 10, arrow);
        graphics.fill(ux + 4, y + 10, ux + 10, y + 11, arrow);
        graphics.fill(ux + 3, y + 3, ux + 4, y + 6, arrow);
        graphics.fill(ux + 2, y + 4, ux + 3, y + 5, arrow);
        hits.add(new Hit(ux, y, ux + 13, y + 16, () -> stepBack(at), Component.translatable("deck_the_fir.decor.undo")));
    }

    /** What the tree wears, one row each in the order added; the opened one shows its settings under its row. */
    private void drawList(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int x, int w, int mouseX, int mouseY, float time) {
        List<Decor.Piece> pieces = at.decor().pieces();
        if (pieces.stream().noneMatch(p -> p.id() == expanded) && bandPiece == 0) {
            expanded = 0;
        }
        int tiers = tierCount(at);
        int content = 0;
        for (Decor.Piece piece : pieces) {
            content += ROW + 1 + (piece.id() == expanded ? editorHeight(piece.kind()) + 1 : 0);
        }
        int visible = listBottom - listTop;
        if (toEnd) {
            scroll = content;
            toEnd = false;
        }
        scroll = Math.max(0.0F, Math.min(scroll, Math.max(0, content - visible)));
        if (pieces.isEmpty()) {
            // Nothing on yet: a little arrow bobs under the "add" buttons.
            int bob = (int) Math.round(Math.sin(time * 4.0) * 1.5);
            int cx = x + w / 2 - 12;
            int cy = listTop + 8 + bob;
            for (int i = 0; i < 4; i++) {
                graphics.fill(cx - i, cy + i, cx + i + 1, cy + i + 1, GOLD_DIM);
            }
            return;
        }
        graphics.enableScissor(x, listTop, x + w, listBottom);
        int y = listTop - Math.round(scroll);
        for (Decor.Piece piece : pieces) {
            y = drawRow(graphics, at, piece, x, y, w, mouseX, mouseY, time, tiers) + 1;
        }
        graphics.disableScissor();
        if (content > visible) {
            // Where in the list the view is: a thin gold thumb at the panel's edge.
            int track = visible - 2;
            int thumb = Math.max(8, track * visible / content);
            int ty = listTop + 1 + Math.round((track - thumb) * scroll / (content - visible));
            graphics.fill(x + w + 1, ty, x + w + 2, ty + thumb, GOLD_DIM);
        }
    }

    private static int editorHeight(Decor.Kind kind) {
        int rows = (kind.styles > 1 ? CHIP_H + 2 : 0) + (kind.shapes > 1 ? CHIP_H + 2 : 0) + (kind.modes > 1 ? CHIP_H + 2 : 0) + CHIP_H + 3
                + (kind.coloured() ? 2 * (SWATCH + 2) : 0);
        return Math.max(58, rows + 6);
    }

    /** A hit kept only where the list shows. */
    private void listHit(int x0, int y0, int x1, int y1, Runnable action, Component name) {
        int top = Math.max(y0, listTop);
        int bottom = Math.min(y1, listBottom);
        if (bottom > top) {
            hits.add(new Hit(x0, top, x1, bottom, action, name));
        }
    }

    private static boolean over(int mouseX, int mouseY, int x0, int y0, int x1, int y1) {
        return mouseX >= x0 && mouseX < x1 && mouseY >= y0 && mouseY < y1;
    }

    /** One decoration's row, and its settings under it when it is open; returns where the next row starts. */
    private int drawRow(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Piece piece, int x, int y, int w, int mouseX, int mouseY,
            float time, int tiers) {
        Decor.Kind kind = piece.kind();
        boolean wide = piece.id() == expanded;
        boolean inList = mouseY >= listTop && mouseY < listBottom;
        boolean over = inList && over(mouseX, mouseY, x, y, x + w, y + ROW);
        if (over) {
            pointed = piece.id();
        }
        graphics.fill(x, y, x + w, y + ROW, wide ? 0x3AFFFFFF : over ? 0x26FFFFFF : 0x14FFFFFF);
        if (wide) {
            graphics.fill(x, y, x + 1, y + ROW, GOLD);
        }
        kindPicture(graphics, kind, piece, x + 4, y + 1, 40, 16, time, 1.0F);
        // A little fir: how it is laid, drawn only over the tiers it covers.
        styleIcon(graphics, kind, piece.style(), x + 50, y + 3, piece, time, piece.from(), piece.to());
        Component name = Component.translatable("deck_the_fir.decor." + kind.id);
        if (kind.styles > 1) {
            name = name.copy().append(": ").append(Component.translatable("deck_the_fir.decor." + kind.id + ".style." + piece.style()));
        }
        listHit(x, y, x + w - 14, y + ROW, () -> {
            expanded = wide ? 0 : piece.id();
            click(wide ? 1.0F : 1.15F);
        }, name);
        // Take it off: a small cross.
        int bx = x + w - 13;
        int by = y + 4;
        boolean overX = inList && over(mouseX, mouseY, bx - 1, by - 2, bx + 11, by + 12);
        graphics.fill(bx, by, bx + 10, by + 10, overX ? 0xFF8E1C23 : 0xFF3A1A1C);
        int cross = overX ? 0xFFFFF0E0 : 0xFFC8A0A0;
        for (int i = 0; i < 6; i++) {
            graphics.fill(bx + 2 + i, by + 2 + i, bx + 3 + i, by + 3 + i, cross);
            graphics.fill(bx + 7 - i, by + 2 + i, bx + 8 - i, by + 3 + i, cross);
        }
        listHit(bx - 1, by - 2, bx + 11, by + 12, () -> takeOff(at, piece), Component.translatable("deck_the_fir.decor.take_off"));
        y += ROW;
        if (!wide) {
            return y;
        }
        int top = y;
        int bottom = y + editorHeight(kind);
        graphics.fill(x, top, x + w, bottom, 0x22FFFFFF);
        graphics.fill(x, top, x + 1, bottom, GOLD);
        y += 4;
        int cx = x + 4;
        if (kind.styles > 1) {
            int row = y;
            for (int s = 0; s < kind.styles; s++) {
                int style = s;
                chip(graphics, cx + s * 22, row, 20, CHIP_H, piece.style() == s, mouseX, mouseY,
                        () -> styleIcon(graphics, kind, style, cx + style * 22 + 2, row + 1, piece, time, 0, Decor.WHOLE),
                        () -> change(at, piece.look(style, piece.shape(), piece.mode(), piece.amount(), piece.colors())),
                        Component.translatable("deck_the_fir.decor." + kind.id + ".style." + s));
            }
            y += CHIP_H + 2;
        }
        if (kind.shapes > 1) {
            int row = y;
            for (int s = 0; s < kind.shapes; s++) {
                int shape = s;
                int rgb = Decor.PALETTE[piece.colors()[0]];
                chip(graphics, cx + s * 22, row, 20, CHIP_H, piece.shape() == s, mouseX, mouseY,
                        () -> bulb(graphics, cx + shape * 22 + 10, row + 7, shape, 0xFF000000 | rgb),
                        () -> change(at, piece.look(piece.style(), shape, piece.mode(), piece.amount(), piece.colors())),
                        Component.translatable("deck_the_fir.decor.lights.shape." + s));
            }
            y += CHIP_H + 2;
        }
        if (kind.modes > 1) {
            int row = y;
            for (int m = 0; m < kind.modes; m++) {
                int mode = m;
                chip(graphics, cx + m * 17, row, 16, CHIP_H, piece.mode() == m, mouseX, mouseY,
                        () -> modeIcon(graphics, cx + mode * 17, row + 7, mode, piece, time),
                        () -> change(at, piece.look(piece.style(), piece.shape(), mode, piece.amount(), piece.colors())),
                        Component.translatable("deck_the_fir.decor.lights.mode." + m));
            }
            y += CHIP_H + 2;
        }
        int amountRow = y;
        for (int a = 1; a <= 3; a++) {
            int amount = a;
            chip(graphics, cx + (a - 1) * 22, amountRow, 20, CHIP_H, piece.amount() == a, mouseX, mouseY,
                    () -> amountIcon(graphics, kind, amount, cx + (amount - 1) * 22 + 1, amountRow + 1, piece),
                    () -> change(at, piece.look(piece.style(), piece.shape(), piece.mode(), amount, piece.colors())),
                    Component.translatable("deck_the_fir.decor.amount." + a));
        }
        y += CHIP_H + 3;
        if (kind.coloured()) {
            drawColours(graphics, at, piece, cx, y, mouseX, mouseY);
        }
        drawBand(graphics, at, piece, x + w - BAND_W - 3, top + 3, bottom - 3, mouseX, mouseY, tiers);
        return bottom;
    }

    /** The palette: chosen colours ringed in gold; a click adds a colour (the fourth is the most) or takes it out. */
    private void drawColours(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Piece piece, int x, int y, int mouseX, int mouseY) {
        int columns = 8;
        for (int i = 0; i < Decor.PALETTE.length; i++) {
            int colour = i;
            int sx = x + (i % columns) * (SWATCH + 2);
            int sy = y + (i / columns) * (SWATCH + 2);
            int place = indexOf(piece.colors(), i);
            boolean over = over(mouseX, mouseY, sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1);
            if (place >= 0) {
                graphics.fill(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, GOLD);
            } else if (over) {
                graphics.fill(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, 0xA0FFFFFF);
            }
            graphics.fill(sx, sy, sx + SWATCH, sy + SWATCH, 0xFF000000 | Decor.PALETTE[i]);
            graphics.fill(sx, sy, sx + SWATCH, sy + 2, 0x30FFFFFF);
            graphics.fill(sx, sy + SWATCH - 2, sx + SWATCH, sy + SWATCH, 0x30000000);
            if (place >= 0 && piece.colors().length > 1) {
                // Which in the row it is: as many dots as its place.
                for (int d = 0; d <= place; d++) {
                    graphics.fill(sx + 1 + d * 2, sy + SWATCH - 3, sx + 2 + d * 2, sy + SWATCH - 2, 0xFF101010);
                }
            }
            listHit(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, () -> pick(at, piece, colour),
                    Component.translatable("deck_the_fir.colour." + colour));
        }
    }

    private void pick(FirTreeBlockEntity at, Decor.Piece piece, int colour) {
        int[] colours = piece.colors();
        int place = indexOf(colours, colour);
        int[] next;
        if (place >= 0) {
            if (colours.length == 1) {
                return;
            }
            next = new int[colours.length - 1];
            for (int i = 0, j = 0; i < colours.length; i++) {
                if (i != place) {
                    next[j++] = colours[i];
                }
            }
        } else if (colours.length < Decor.MAX_COLORS) {
            next = Arrays.copyOf(colours, colours.length + 1);
            next[colours.length] = colour;
        } else {
            next = colours.clone();
            next[next.length - 1] = colour;
        }
        change(at, piece.look(piece.style(), piece.shape(), piece.mode(), piece.amount(), next));
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return -1;
    }

    // --- Where on the tree --------------------------------------------------------------------------------------------------

    private static int tierCount(FirTreeBlockEntity at) {
        return (int) at.model().limbs().stream().mapToInt(FirModel.Limb::tier).distinct().count();
    }

    /** The screen height of tier {@code i} (0 the lowest) on the little fir from {@code y0} (its star) to {@code y1}. */
    private static int tierY(int i, int tiers, int y0, int y1) {
        int top = y0 + 8;
        int bottom = y1 - 3;
        return tiers <= 1 ? bottom : bottom - i * (bottom - top) / (tiers - 1);
    }

    private static int lowTier(Decor.Piece piece, int tiers) {
        for (int i = 0; i < tiers; i++) {
            if (Decor.tierShare(i, tiers) >= piece.from()) {
                return i;
            }
        }
        return tiers - 1;
    }

    private static int highTier(Decor.Piece piece, int tiers) {
        for (int i = tiers - 1; i >= 0; i--) {
            if (Decor.tierShare(i, tiers) <= piece.to()) {
                return i;
            }
        }
        return 0;
    }

    /**
     * A little fir of the tree's own tiers, the ones the decoration covers lit and dotted in its colours, a gold bracket beside
     * them. A press moves the nearer end of the band to the tier under the cursor, and a drag goes on moving it; the star on
     * top takes the whole tree again.
     */
    private void drawBand(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Piece piece, int x, int y0, int y1, int mouseX, int mouseY,
            int tiers) {
        int cx = x + BAND_W / 2 + 2;
        int low = Math.min(lowTier(piece, tiers), highTier(piece, tiers));
        int high = Math.max(lowTier(piece, tiers), highTier(piece, tiers));
        boolean over = over(mouseX, mouseY, x, y0, x + BAND_W, y1) && mouseY >= listTop && mouseY < listBottom;
        graphics.fill(x, y0, x + BAND_W, y1, over || bandPiece == piece.id() ? 0x30FFFFFF : 0x18FFFFFF);
        graphics.fill(cx, tierY(0, tiers, y0, y1) - 1, cx + 1, y1, 0xFF5A3A22);
        for (int i = 0; i < tiers; i++) {
            int ty = tierY(i, tiers, y0, y1);
            int half = 2 + (BAND_W / 2 - 4) * (tiers - 1 - i) / Math.max(1, tiers - 1);
            boolean in = i >= low && i <= high;
            graphics.fill(cx - half, ty, cx + half + 1, ty + 2, in ? NEEDLES : 0xFF1A2A20);
            if (in) {
                graphics.fill(cx - half, ty, cx + half + 1, ty + 1, 0xFF3F8A4C);
                int[] colours = piece.colors();
                int dot = piece.kind() == Decor.Kind.SNOW ? SNOW : 0xFF000000 | Decor.PALETTE[colours[i % colours.length]];
                graphics.fill(cx - half, ty + 1, cx - half + 1, ty + 2, dot);
                graphics.fill(cx + half, ty + 1, cx + half + 1, ty + 2, dot);
                graphics.fill(cx, ty + 1, cx + 1, ty + 2, dot);
            }
        }
        // The bracket of the band, beside the tiers.
        int top = tierY(high, tiers, y0, y1) - 1;
        int bottom = tierY(low, tiers, y0, y1) + 3;
        graphics.fill(x + 1, top, x + 2, bottom, GOLD);
        graphics.fill(x + 1, top, x + 4, top + 1, GOLD);
        graphics.fill(x + 1, bottom - 1, x + 4, bottom, GOLD);
        // The star: the whole tree.
        int sy = y0 + 3;
        boolean whole = piece.whole();
        boolean overStar = over(mouseX, mouseY, cx - 4, y0, cx + 5, y0 + 7) && mouseY >= listTop;
        int star = whole ? 0xFFFFE27A : overStar ? GOLD : GOLD_DIM;
        graphics.fill(cx - 2, sy, cx + 3, sy + 1, star);
        graphics.fill(cx, sy - 2, cx + 1, sy + 3, star);
        graphics.fill(cx - 1, sy - 1, cx + 2, sy + 2, star);
        listHit(cx - 4, y0, cx + 5, y0 + 7, () -> {
            if (!whole) {
                change(at, piece.band(0, Decor.WHOLE));
            }
        }, Component.translatable("deck_the_fir.decor.whole"));
        listHit(x, y0 + 7, x + BAND_W, y1, () -> pressBand(at, piece, mouseY, tiers, y0, y1),
                Component.translatable("deck_the_fir.decor.where"));
    }

    private int nearestTier(int mouseY, int tiers, int y0, int y1) {
        int best = 0;
        int off = Integer.MAX_VALUE;
        for (int i = 0; i < tiers; i++) {
            int d = Math.abs(tierY(i, tiers, y0, y1) + 1 - mouseY);
            if (d < off) {
                off = d;
                best = i;
            }
        }
        return best;
    }

    private void pressBand(FirTreeBlockEntity at, Decor.Piece piece, int mouseY, int tiers, int y0, int y1) {
        int tier = nearestTier(mouseY, tiers, y0, y1);
        int low = lowTier(piece, tiers);
        int high = highTier(piece, tiers);
        bandTop = Math.abs(tier - high) < Math.abs(tier - low) || (tier > high);
        if (tier < low) {
            bandTop = false;
        }
        bandPiece = piece.id();
        bandY0 = y0;
        bandY1 = y1;
        remember(at);
        moveBand(at, piece, tier, tiers);
    }

    /** While the left button stays down after a press on the little fir, the band's end follows the cursor tier by tier. */
    private void dragBand(FirTreeBlockEntity at, int mouseY) {
        if (bandPiece == 0) {
            return;
        }
        Decor.Piece piece = at.decor().get(bandPiece);
        if (piece == null || !leftDown()) {
            bandPiece = 0;
            return;
        }
        int tiers = tierCount(at);
        moveBand(at, piece, nearestTier(mouseY, tiers, bandY0, bandY1), tiers);
    }

    private static boolean leftDown() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // SDL's mask of the buttons down: the left one is its first bit (SDL_BUTTON_LMASK).
            return (SDLMouse.SDL_GetMouseState(stack.mallocFloat(1), stack.mallocFloat(1)) & 1) != 0;
        }
    }

    private void moveBand(FirTreeBlockEntity at, Decor.Piece piece, int tier, int tiers) {
        int low = lowTier(piece, tiers);
        int high = highTier(piece, tiers);
        if (bandTop) {
            high = Math.max(low, tier);
        } else {
            low = Math.min(high, tier);
        }
        int from = low == 0 ? 0 : Decor.tierShare(low, tiers);
        int to = high == tiers - 1 ? Decor.WHOLE : Decor.tierShare(high, tiers);
        if (from != piece.from() || to != piece.to()) {
            owner.setPiece(piece.band(from, to));
            click(1.6F + 0.4F * tier / Math.max(1, tiers - 1));
        }
    }

    // --- Buttons and names ------------------------------------------------------------------------------------------------

    /** A button in the opened decoration: gold-edged when chosen, lit under the cursor. */
    private void chip(GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean chosen, int mouseX, int mouseY, Runnable icon,
            Runnable action, Component name) {
        boolean over = over(mouseX, mouseY, x, y, x + w, y + h) && mouseY >= listTop && mouseY < listBottom;
        if (chosen) {
            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, GOLD);
        }
        graphics.fill(x, y, x + w, y + h, chosen ? 0xFF24402C : over ? 0xFF223328 : 0xFF17261D);
        icon.run();
        listHit(x, y, x + w, y + h, chosen ? null : action, name);
    }

    /** The ribbon that opens and shuts the panel, on its left edge, or at the screen's edge while it is shut. */
    private void drawHandle(GuiGraphicsExtractor graphics, int left, int height, int mouseX, int mouseY, FirTreeBlockEntity at) {
        int y0 = height / 2 - HANDLE_H / 2;
        boolean over = mouseX >= left - HANDLE_W - 2 && mouseX < left && mouseY >= y0 && mouseY < y0 + HANDLE_H;
        int x1 = left;
        int x0 = left - HANDLE_W - (over ? 2 : 0);
        graphics.fill(x0, y0, x1, y0 + HANDLE_H, RIBBON);
        graphics.fill(x0, y0, x0 + 1, y0 + HANDLE_H, RIBBON_DARK);
        graphics.fill(x0, y0 + HANDLE_H - 1, x1, y0 + HANDLE_H, RIBBON_DARK);
        graphics.fill(x0 + 2, y0 + 2, x1 - 2, y0 + 3, over ? GOLD : GOLD_DIM);
        graphics.fill(x0 + 2, y0 + HANDLE_H - 3, x1 - 2, y0 + HANDLE_H - 2, over ? GOLD : GOLD_DIM);
        // A bauble on the ribbon: the box of the tree's finery; a bare tree's box glints now and then, inviting a look.
        int cx = (x0 + x1) / 2;
        int cy = y0 + HANDLE_H / 2;
        graphics.fill(cx - 1, cy - 6, cx + 1, cy - 4, GOLD);
        boolean glint = !open && at.decor().isBare() && (System.currentTimeMillis() / 300L) % 8L == 0L;
        ball(graphics, cx, cy, 4, over || glint ? 0xFFF2D27A : GOLD);
        hits.add(new Hit(x0, y0, x1, y0 + HANDLE_H, this::toggle,
                Component.translatable(open ? "deck_the_fir.decor.close" : "deck_the_fir.decor.open")));
    }

    private void drawName(GuiGraphicsExtractor graphics, Component name, int right, int mouseY) {
        Font font = Minecraft.getInstance().font;
        int w = font.width(name) + 8;
        int x = Math.max(2, right - w - 4);
        int y = Math.max(2, mouseY - 6);
        graphics.nextStratum();
        graphics.fill(x, y, x + w, y + 13, 0xF0101A14);
        graphics.fill(x, y, x + w, y + 1, GOLD_DIM);
        graphics.fill(x, y + 12, x + w, y + 13, GOLD_DIM);
        graphics.text(font, name, x + 4, y + 3, 0xFFF4EAD0, false);
    }

    // --- Pictures ---------------------------------------------------------------------------------------------------------

    private static int dim(int argb, float share) {
        int r = (int) ((argb >> 16 & 0xFF) * share);
        int g = (int) ((argb >> 8 & 0xFF) * share);
        int b = (int) ((argb & 0xFF) * share);
        return (argb & 0xFF000000) | r << 16 | g << 8 | b;
    }

    private static int blend(int from, int to, float share) {
        int r = (int) ((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * share);
        int g = (int) ((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * share);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * share);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int colour(Decor.Piece piece, int i, float share) {
        int[] colours = piece.colors();
        return dim(0xFF000000 | Decor.PALETTE[colours[Math.floorMod(i, colours.length)]], share);
    }

    private static void ball(GuiGraphicsExtractor graphics, int cx, int cy, int r, int argb) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.round(Math.sqrt(r * r - dy * dy + 0.5));
            graphics.fill(cx - half, cy + dy, cx + half, cy + dy + 1, argb);
        }
        graphics.fill(cx - r / 2 - 1, cy - r / 2 - 1, cx - r / 2 + 1, cy - r / 2, 0x90FFFFFF);
    }

    private static void bulb(GuiGraphicsExtractor graphics, int cx, int cy, int shape, int argb) {
        switch (shape) {
            case Decor.CONE -> {
                graphics.fill(cx - 2, cy - 3, cx + 2, cy, argb);
                graphics.fill(cx - 1, cy, cx + 1, cy + 3, argb);
                graphics.fill(cx - 1, cy - 5, cx + 1, cy - 3, 0xFF2A3A2A);
            }
            case Decor.TINY -> {
                graphics.fill(cx - 5, cy, cx - 4, cy + 1, argb);
                graphics.fill(cx, cy - 2, cx + 1, cy - 1, argb);
                graphics.fill(cx + 4, cy + 1, cx + 5, cy + 2, argb);
            }
            default -> {
                ball(graphics, cx, cy + 1, 3, argb);
                graphics.fill(cx - 1, cy - 4, cx + 1, cy - 2, 0xFF2A3A2A);
            }
        }
    }

    /** A little fir, the canvas of the style pictures; rows outside {@code r0..r1} drawn darker. */
    private static void fir(GuiGraphicsExtractor graphics, int x, int y, int w, int h, float share, int r0, int r1) {
        int cx = x + w / 2;
        for (int r = 0; r < h; r++) {
            int half = Math.max(1, (r + 1) * w / (2 * h));
            float lit = r >= r0 && r <= r1 ? share : share * 0.45F;
            graphics.fill(cx - half, y + r, cx + half, y + r + 1, dim(r % 3 == 2 ? NEEDLES_DARK : NEEDLES, lit));
        }
    }

    /** The kind in a small button: its own thing in its own colours. */
    private static void kindIcon(GuiGraphicsExtractor graphics, Decor.Kind kind, Decor.Piece piece, int x, int y, float time, float share) {
        switch (kind) {
            case LIGHTS -> {
                for (int i = 0; i < 13; i++) {
                    int sag = (int) Math.round(Math.sin(i / 12.0 * Math.PI) * 3);
                    graphics.fill(x + 1 + i, y + 2 + sag, x + 2 + i, y + 3 + sag, dim(0xFF2C4A2A, share));
                }
                for (int i = 0; i < 3; i++) {
                    int bx = x + 3 + i * 5;
                    int sag = (int) Math.round(Math.sin((bx - x - 1) / 12.0 * Math.PI) * 3);
                    float on = DecorDraw.brightness(piece.mode(), i, time);
                    ball(graphics, bx, y + 6 + sag, 2, colour(piece, i, share * (0.5F + 0.5F * on)));
                }
            }
            case GARLAND -> {
                for (int i = 0; i < 14; i++) {
                    int wave = (int) Math.round(Math.sin(i / 2.5) * 2);
                    float glint = 0.75F + 0.25F * (float) Math.sin(time * 3 + i * 0.9);
                    graphics.fill(x + 1 + i, y + 5 + wave, x + 2 + i, y + 8 + wave, colour(piece, i / 4, share * glint));
                }
            }
            case BEADS -> {
                for (int i = 0; i < 5; i++) {
                    int bx = x + 1 + i * 3;
                    int sag = (int) Math.round(Math.sin(i / 4.0 * Math.PI) * 4);
                    graphics.fill(bx, y + 3 + sag, bx + 2, y + 5 + sag, colour(piece, i, share));
                }
            }
            case RAIN -> {
                graphics.fill(x + 1, y + 1, x + 15, y + 3, dim(NEEDLES, share));
                for (int i = 0; i < 6; i++) {
                    float glint = 0.7F + 0.3F * (float) Math.sin(time * 4 + i * 1.7);
                    graphics.fill(x + 2 + i * 2, y + 3, x + 3 + i * 2, y + 9 + i % 2 * 2, colour(piece, i, share * glint));
                }
            }
            case SNOW -> {
                fir(graphics, x + 2, y, 12, 12, share, 0, 12);
                for (int r : new int[] {3, 6, 9}) {
                    int half = Math.max(1, (r + 1) * 12 / 24);
                    graphics.fill(x + 8 - half, y + r, x + 8 + half, y + r + 1, dim(SNOW, share));
                }
            }
        }
    }

    /** The kind's picture in its own colours, as on the tree. */
    private static void kindPicture(GuiGraphicsExtractor graphics, Decor.Kind kind, Decor.Piece layer, int x, int y, int w, int h, float time,
            float share) {
        switch (kind) {
            case LIGHTS -> {
                for (int i = 0; i < w; i++) {
                    int sag = (int) Math.round(Math.sin((i % 13) / 13.0 * Math.PI) * 3);
                    graphics.fill(x + i, y + 4 + sag, x + i + 1, y + 5 + sag, dim(0xFF2C4A2A, share));
                }
                for (int i = 0; i < 6; i++) {
                    int bx = x + 3 + i * 7;
                    int sag = (int) Math.round(Math.sin(((bx - x) % 13) / 13.0 * Math.PI) * 3);
                    float on = DecorDraw.brightness(layer.mode(), i, time);
                    bulb(graphics, bx, y + 9 + sag, layer.shape(), colour(layer, i, share * (0.45F + 0.55F * on)));
                }
            }
            case GARLAND -> {
                for (int i = 0; i < w; i++) {
                    int wave = (int) Math.round(Math.sin(i / 6.0) * 3);
                    int thick = 1 + layer.amount();
                    float glint = 0.75F + 0.25F * (float) Math.sin(time * 3 + i * 0.9);
                    graphics.fill(x + i, y + 7 + wave - thick / 2, x + i + 1, y + 8 + wave + thick / 2, colour(layer, i / 5, share * glint));
                }
            }
            case BEADS -> {
                int size = 1 + layer.amount();
                for (int i = 0; i < 9; i++) {
                    int bx = x + 2 + i * 4;
                    int sag = (int) Math.round(Math.sin(i / 8.0 * Math.PI) * 5);
                    graphics.fill(bx, y + 3 + sag, bx + size, y + 3 + sag + size, colour(layer, i, share));
                }
            }
            case RAIN -> {
                graphics.fill(x, y + 1, x + w, y + 3, dim(NEEDLES, share));
                int each = 2 + layer.amount() * 2;
                for (int i = 0; i < each * 2; i++) {
                    int sx = x + 2 + i * (w - 4) / (each * 2);
                    int len = layer.style() == 1 ? 9 + (i * 5) % 5 : 5 + (i * 3) % 3;
                    float glint = 0.7F + 0.3F * (float) Math.sin(time * 4 + i * 1.7);
                    graphics.fill(sx, y + 3, sx + 1, y + 3 + len, colour(layer, i, share * glint));
                }
            }
            case SNOW -> {
                fir(graphics, x + 10, y, 20, 16, share, 0, 16);
                int lumps = 2 + layer.amount() * 2;
                for (int i = 0; i < lumps; i++) {
                    int row = 3 + i * 12 / lumps;
                    int half = Math.max(1, (row + 1) * 20 / 32);
                    graphics.fill(x + 20 - half + 1, y + row, x + 20 + half - 1, y + row + 1, dim(SNOW, share));
                }
            }
        }
    }

    /** How a kind is laid, on a little fir 16 x 12; only the rows of the band {@code from..to} carry it. */
    private static void styleIcon(GuiGraphicsExtractor graphics, Decor.Kind kind, int style, int x, int y, Decor.Piece layer, float time, int from,
            int to) {
        int r0 = 11 - Math.round(to * 11.0F / Decor.WHOLE);
        int r1 = 11 - Math.round(from * 11.0F / Decor.WHOLE);
        if (kind == Decor.Kind.RAIN) {
            fir(graphics, x + 1, y, 16, 12, 1.0F, r0, r1);
            for (int i = 0; i < 6; i++) {
                int r = 3 + (i % 3) * 3;
                if (r < r0 - 1 || r > r1 + 1) {
                    continue;
                }
                int len = style == 1 ? 4 : 2;
                int half = Math.max(1, (r + 1) * 16 / 24);
                int sx = x + 9 + (i < 3 ? -half : half - 1);
                graphics.fill(sx, y + r, sx + 1, y + Math.min(12, r + len), colour(layer, i, 1.0F));
            }
            return;
        }
        if (kind == Decor.Kind.SNOW) {
            fir(graphics, x + 1, y, 16, 12, 1.0F, r0, r1);
            for (int r = 1; r < 12; r += 2) {
                if (r < r0 || r > r1) {
                    continue;
                }
                int half = Math.max(1, (r + 1) * 16 / 24);
                graphics.fill(x + 9 - half + 1, y + r, x + 9 + half - 1, y + r + 1, SNOW);
            }
            return;
        }
        fir(graphics, x + 1, y, 16, 12, 1.0F, r0, r1);
        int cx = x + 9;
        switch (style) {
            case Decor.SPIRAL -> {
                for (int r = Math.max(2, r0); r <= Math.min(11, r1); r++) {
                    int half = Math.max(1, (r + 1) * 16 / 24);
                    int dx = (int) Math.round(Math.sin(r * 1.1) * half);
                    graphics.fill(cx + dx, y + r, cx + dx + 1, y + r + 1, colour(layer, r, 1.0F));
                }
            }
            case Decor.SWAGS -> {
                for (int row : new int[] {5, 10}) {
                    int at = Math.max(r0, Math.min(r1, row));
                    if (row != at && Math.abs(row - at) > 2) {
                        continue;
                    }
                    int half = Math.max(1, (at + 1) * 16 / 24);
                    for (int dx = -half; dx < half; dx++) {
                        int sag = (int) Math.round(Math.sin(((dx + half) % 5) / 5.0 * Math.PI));
                        graphics.fill(cx + dx, y + at + sag, cx + dx + 1, y + at + sag + 1, colour(layer, dx + at, 1.0F));
                    }
                }
            }
            case Decor.STRANDS -> {
                for (int s = -2; s <= 2; s++) {
                    for (int r = Math.max(1, r0); r <= Math.min(11, r1); r++) {
                        int dx = s * r * 2 / 7;
                        graphics.fill(cx + dx, y + r, cx + dx + 1, y + r + 1, colour(layer, s + 2, 1.0F));
                    }
                }
            }
            default -> {
                for (int row : new int[] {4, 7, 11}) {
                    if (row < r0 || row > r1) {
                        continue;
                    }
                    int half = Math.max(1, (row + 1) * 16 / 24);
                    graphics.fill(cx - half - 1, y + row, cx - half, y + row + 1, colour(layer, row, 1.0F));
                    graphics.fill(cx + half, y + row, cx + half + 1, y + row + 1, colour(layer, row + 1, 1.0F));
                }
            }
        }
    }

    /** Four bulbs playing the mode, live. */
    private static void modeIcon(GuiGraphicsExtractor graphics, int x, int y, int mode, Decor.Piece layer, float time) {
        for (int i = 0; i < 4; i++) {
            float on = DecorDraw.brightness(mode, i, time);
            int argb = colour(layer, i, 0.3F + 0.7F * on);
            graphics.fill(x + i * 4 + 1, y - 1, x + i * 4 + 3, y + 2, argb);
            if (on > 0.8F) {
                graphics.fill(x + i * 4 + 1, y - 2, x + i * 4 + 3, y + 3, dim(argb, 0.8F));
            }
        }
    }

    /** How much: more of the kind's own thing. */
    private static void amountIcon(GuiGraphicsExtractor graphics, Decor.Kind kind, int amount, int x, int y, Decor.Piece layer) {
        switch (kind) {
            case GARLAND -> graphics.fill(x + 1, y + 6 - amount / 2, x + 17, y + 7 + amount / 2 + (amount == 3 ? 1 : 0), colour(layer, 0, 1.0F));
            case BEADS -> {
                int size = amount + 1;
                for (int i = 0; i < 4; i++) {
                    graphics.fill(x + 1 + i * 4, y + 6 - size / 2, x + 1 + i * 4 + size, y + 6 - size / 2 + size, colour(layer, i, 1.0F));
                }
            }
            case SNOW -> {
                fir(graphics, x + 1, y, 16, 12, 1.0F, 0, 12);
                for (int i = 0; i < amount * 2; i++) {
                    int row = 2 + i * 9 / (amount * 2);
                    int half = Math.max(1, (row + 1) * 16 / 24);
                    graphics.fill(x + 9 - half + 1, y + row, x + 9 + half - 1, y + row + 1, SNOW);
                }
            }
            default -> {
                int count = new int[] {3, 5, 8}[amount - 1];
                for (int i = 0; i < count; i++) {
                    int px = x + 1 + (i * 16) / count;
                    int py = y + 4 + (i % 2) * 4;
                    graphics.fill(px, py, px + 2, py + 2, colour(layer, i, 1.0F));
                }
            }
        }
    }
}
