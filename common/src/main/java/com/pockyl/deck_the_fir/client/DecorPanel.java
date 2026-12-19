package com.pockyl.deck_the_fir.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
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
 * The tree's dressing box: a wooden box lined with green cloth that slides in from the right edge of the screen when the bauble
 * hanging there is clicked. Red tabs down its side turn its pages: the ready dresses first, then one page for each kind of
 * decoration. A kind's page shows what of it the tree wears as a row of buttons with a plus at the end, and below it the one
 * chosen: how it is laid, the bulbs and how they play, how much, the colours, and at the right a fir whose two gold pointers
 * say which tiers it covers. Every change shows on the tree at once and can be stepped back. How the box looks: {@link PanelArt}.
 */
final class DecorPanel implements ScreenOverlay {
    /** The click of the panel's buttons. 26.4: block sounds are data-driven sets, no longer constants of SoundEvents. */
    private static final Holder<SoundEvent> AMETHYST_HIT = Holder.direct(
            SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("block.amethyst_block.hit")));
    private static final int WIDTH = 152;
    private static final int MARGIN = 4;
    /** On a big screen the box stays this tall, rather than half empty down to the bottom. */
    private static final int TALLEST = 262;
    /** Above the box: room for the snow and the bows on it. */
    private static final int TOP = 10;
    /** The wooden frame with the shade it throws on the cloth. */
    private static final int FRAME = 10;
    /** From the box's top edge to its first row: the garland and the page's name. */
    private static final int HEADER = 38;
    private static final int TAB_W = 24;
    private static final int TAB_OUT = 21;
    private static final int TAB_PITCH = 24;
    private static final int TABS = 1 + Decor.Kind.values().length;
    private static final int BUTTON_W = 19;
    private static final int BUTTON_H = 18;
    private static final int PITCH = 20;
    private static final int CAPTION = 10;
    private static final int GAP = 3;
    /** The decorations of a kind shown at once in its row; the wheel moves on to the others. */
    private static final int SHOWN = 5;
    private static final int BAND_W = 30;
    private static final int SWATCH_Y = 14;
    private static final float SLIDE_SECONDS = 0.35F;
    private static final float PRESS_SECONDS = 0.16F;
    private static final int HISTORY = 30;

    private static final int CREAM = 0xFFF6E7C1;
    private static final int GOLD = 0xFFF6D46F;
    private static final int GOLD_DIM = 0xFFA8741F;
    private static final int SNOW = 0xFFF6FAFF;

    /** The lights of the garland over the box, while it shows no string of the tree's. */
    private static final int[] GARLAND = {Decor.RED, Decor.GOLD, Decor.GREEN, Decor.BLUE};

    /** Remembered until the game closes: the panel was left open. */
    private static boolean open;
    /** The page turned to: 0 the ready dresses, then one for each kind. Remembered too. */
    private static int page;

    /** A whole dress in one click: what it puts on. */
    private record Preset(String id, List<Decor.Piece> pieces) {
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
            new Preset("classic", List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SPIRAL, Decor.ROUND, Decor.TWINKLE, 2, 0, W, Decor.WARM_WHITE),
                    wear(Decor.Kind.GARLAND, Decor.SPIRAL, 0, 0, 2, 0, W, Decor.GOLD),
                    wear(Decor.Kind.BEADS, Decor.SWAGS, 0, 0, 2, 0, W, Decor.RED))),
            new Preset("nordic", List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SPIRAL, Decor.TINY, Decor.TWINKLE, 3, 0, W, Decor.WARM_WHITE),
                    wear(Decor.Kind.BEADS, Decor.SWAGS, 0, 0, 1, 0, W, Decor.SILVER, 11),
                    wear(Decor.Kind.RAIN, 1, 0, 0, 1, 0, W, Decor.SILVER),
                    wear(Decor.Kind.SNOW, 0, 0, 0, 2, 0, W, Decor.WARM_WHITE))),
            new Preset("candy", List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SWAGS, Decor.ROUND, Decor.ALTERNATE, 2, 0, W, Decor.RED, 11),
                    wear(Decor.Kind.GARLAND, Decor.SPIRAL, 0, 0, 2, 0, W, Decor.RED, 11))),
            new Preset("victorian", List.of(
                    wear(Decor.Kind.LIGHTS, Decor.TIPS, Decor.CONE, Decor.TWINKLE, 2, 0, W, Decor.WARM_WHITE),
                    wear(Decor.Kind.GARLAND, Decor.SWAGS, 0, 0, 2, 0, W, Decor.GOLD),
                    wear(Decor.Kind.BEADS, Decor.SPIRAL, 0, 0, 2, 0, W, 14, Decor.GOLD))),
            new Preset("rainbow", List.of(
                    wear(Decor.Kind.LIGHTS, Decor.SPIRAL, Decor.ROUND, Decor.CHASE, 3, 0, W, Decor.RED, Decor.GOLD, Decor.GREEN, Decor.BLUE),
                    wear(Decor.Kind.GARLAND, Decor.SPIRAL, 0, 0, 1, 0, W, 8, 6, 9),
                    wear(Decor.Kind.BEADS, Decor.SWAGS, 0, 0, 2, 0, W, 3, 5))),
            new Preset("bare", List.of()));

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
    private final PanelArt art = new PanelArt();
    private float slide;
    private long last;
    private final List<Hit> hits = new ArrayList<>();
    /** The decoration chosen on its kind's page, by id; the kind's last one when it is of another kind or gone. */
    private int chosen;
    /** The first decoration of the kind shown in its row. */
    private int first;
    /** The decoration the cursor is over, drawn lit up on the tree; 0 for none. */
    private int pointed;
    private boolean overBauble;
    /** Where and when the mouse last pressed, for the button under it to sink. */
    private double pressX;
    private double pressY;
    private long pressedAt;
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
        int left = left(minecraft.getWindow().getGuiScaledWidth());
        return slide > 0.02F && mouseX >= left && mouseY >= TOP && mouseY < bottom(minecraft.getWindow().getGuiScaledHeight());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY) && hit.action() != null) {
                pressX = mouseX;
                pressY = mouseY;
                pressedAt = System.nanoTime();
                art.burst(mouseX, mouseY);
                hit.action().run();
                return true;
            }
        }
        return true;
    }

    @Override
    public void mouseScrolled(double mouseX, double mouseY, double amount) {
        first -= (int) Math.signum(amount);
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
        chosen = piece.id();
        page = kind.ordinal() + 1;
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
        click(1.5F);
    }

    private void stepBack(FirTreeBlockEntity at) {
        if (history.isEmpty()) {
            click(0.6F);
            return;
        }
        List<Decor.Piece> before = history.pop();
        owner.dressAll(before);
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

    /** Whether the box is open (or opening), not shut to its bauble. */
    static boolean isOpen() {
        return open;
    }

    /** Opens the box when it is shut, as a click on its bauble does. */
    void openNow() {
        if (!open) {
            toggle();
        }
    }

    /**
     * Whether a screen of its own hosts the panel (tracked hands, VR) and its pointer is held down there: the game's mouse
     * button is not, as the screen's pointer is the controller's.
     */
    boolean pointerHeld;

    /** Whether the box has slid shut. */
    boolean isShut() {
        return !open && slide <= 0.0F;
    }

    private void toggle() {
        open = !open;
        click(open ? 1.3F : 1.0F);
        // The box is set moving: what hangs on it lags behind and swings.
        art.pull(open ? 70.0F : -70.0F);
    }

    private void turnTo(int next) {
        page = next;
        first = 0;
        art.pull(16.0F);
        art.flash();
        click(1.25F);
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(AMETHYST_HIT, pitch, 0.35F));
    }

    // --- Drawing ----------------------------------------------------------------------------------------------------------

    private static int bottom(int height) {
        return Math.min(height - MARGIN, TOP + TALLEST);
    }

    /** Where the box's left edge is now: it slides in a little too far and settles back. */
    private int left(int width) {
        float t = slide - 1.0F;
        float eased = 1.0F + 2.0F * t * t * t + t * t;
        return width - Math.round((WIDTH + MARGIN) * eased);
    }

    @Override
    public void render(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = last == 0L ? 0.0F : Math.min(0.1F, (now - last) / 1.0E9F);
        last = now;
        float time = now / 1.0E9F % 10000.0F;
        slide = Math.clamp(slide + (open ? dt : -dt) / SLIDE_SECONDS, 0.0F, 1.0F);
        hits.clear();
        pointed = 0;
        FirTreeBlockEntity at = tree.get();
        if (at == null) {
            DecorDraw.highlight = 0;
            return;
        }
        art.tick(dt, time);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int left = left(width);
        int bottom = bottom(height);
        Decor.Piece piece = chosenPiece(at);
        if (slide > 0.0F) {
            drawTabs(graphics, at, left, mouseX, mouseY);
            PanelArt.nine(graphics, PanelArt.PANEL, left, TOP, WIDTH, bottom - TOP, 0, 0, 56, 56, 12);
            art.snowfall(graphics, left + 8, TOP + 8, WIDTH - 16, bottom - TOP - 16);
            drawTitle(graphics, left);
            int x = left + FRAME;
            int w = WIDTH - FRAME * 2;
            int y0 = TOP + HEADER;
            int y1 = bottom - FRAME - 1;
            if (page == 0) {
                drawSets(graphics, at, x, y0, w, y1 - BUTTON_H - GAP, mouseX, mouseY, time);
            } else {
                drawKind(graphics, at, Decor.Kind.values()[page - 1], piece, x, y0, w, y1, mouseX, mouseY, time);
            }
            drawUndo(graphics, at, x, y1 - BUTTON_H, mouseX, mouseY);
            // The garland over the box shows the string of lights being changed, as it will be on the tree.
            boolean lights = piece != null && piece.kind() == Decor.Kind.LIGHTS;
            art.top(graphics, left, TOP, WIDTH, lights ? piece.colors() : GARLAND, lights ? piece.shape() : Decor.ROUND,
                    lights ? piece.mode() : Decor.TWINKLE);
            art.holly(graphics, left - 5, bottom - 10);
            art.holly(graphics, left + WIDTH - 17, bottom - 10);
        }
        drawBauble(graphics, at, left, height, mouseX, mouseY);
        dragBand(at, mouseY);
        Hit hovered = null;
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                hovered = hit;
            }
        }
        DecorDraw.highlight = slide > 0.5F ? pointed : 0;
        art.sparks(graphics);
        if (hovered != null && hovered.name() != null && bandPiece == 0) {
            drawName(graphics, hovered.name(), mouseX, mouseY);
        }
    }

    /** The decoration the open page is about, or null. */
    private Decor.Piece chosenPiece(FirTreeBlockEntity at) {
        if (page == 0) {
            return null;
        }
        Decor.Kind kind = Decor.Kind.values()[page - 1];
        Decor.Piece piece = null;
        for (Decor.Piece worn : at.decor().pieces()) {
            if (worn.kind() == kind && (piece == null || piece.id() != chosen)) {
                piece = worn;
            }
        }
        chosen = piece == null ? 0 : piece.id();
        return piece;
    }

    private static Component pageName(int page) {
        return Component.translatable(page == 0 ? "deck_the_fir.decor.sets" : "deck_the_fir.decor." + Decor.Kind.values()[page - 1].id);
    }

    /** The page's name between two gold lines. */
    private static void drawTitle(GuiGraphicsExtractor graphics, int left) {
        Font font = Minecraft.getInstance().font;
        Component name = pageName(page);
        int w = font.width(name);
        int x = left + (WIDTH - w) / 2;
        int y = TOP + HEADER - 11;
        graphics.text(font, name, x, y, CREAM, true);
        graphics.fill(left + 14, y + 3, x - 5, y + 4, GOLD_DIM);
        graphics.fill(x + w + 4, y + 3, left + WIDTH - 14, y + 4, GOLD_DIM);
    }

    /** The red tabs down the box's left side, one for each page; gold dots on a kind's tab: how many of it the tree wears. */
    private void drawTabs(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int left, int mouseX, int mouseY) {
        boolean bare = at.decor().isBare();
        for (int i = 0; i < TABS; i++) {
            int tab = i;
            boolean here = page == i;
            int y = TOP + 18 + i * TAB_PITCH;
            int x = left - Math.round(TAB_OUT * Math.min(1.0F, slide * 1.6F)) - (here ? 2 : 0);
            boolean over = over(mouseX, mouseY, x, y, left, y + 22);
            PanelArt.sprite(graphics, PanelArt.BUTTONS, x, y, here ? 48 : over ? 24 : 0, 20, TAB_W, 22);
            PanelArt.sprite(graphics, PanelArt.ICONS, x + (over && !here ? 2 : 3), y + 3, i * 16, 0, 16, 16);
            if (i > 0) {
                Decor.Kind kind = Decor.Kind.values()[i - 1];
                int worn = (int) at.decor().pieces().stream().filter(p -> p.kind() == kind).count();
                for (int d = 0; d < Math.min(worn, 5); d++) {
                    graphics.fill(x + 1, y + 17 - d * 3, x + 3, y + 19 - d * 3, GOLD);
                }
            }
            if (bare && i < 2) {
                art.twinkle(graphics, x + 11, y + 1, i * 0.8F);
            }
            hits.add(new Hit(x, y, left, y + 22, here ? null : () -> turnTo(tab), pageName(i)));
        }
    }

    /** The bauble on its thread: from the screen's top while the box is shut, under the tabs while it is open. */
    private void drawBauble(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int left, int height, int mouseX, int mouseY) {
        int x = Math.min(left, graphics.guiWidth()) - TAB_OUT - 1;
        int tabsEnd = TOP + 18 + TABS * TAB_PITCH - 4;
        int from = Math.round(Mth.lerp(slide, 0.0F, tabsEnd));
        int y = Math.round(Mth.lerp(slide, height * 0.4F, tabsEnd + 9));
        boolean over = over(mouseX, mouseY, x - 2, y, x + PanelArt.BAUBLE_W + 2, y + PanelArt.BAUBLE_H);
        if (over && !overBauble) {
            art.pull(34.0F);
        }
        overBauble = over;
        art.bauble(graphics, x, from, y, over, !open && at.decor().isBare());
        hits.add(new Hit(x - 2, y, x + PanelArt.BAUBLE_W + 2, y + PanelArt.BAUBLE_H, this::toggle,
                Component.translatable(open ? "deck_the_fir.decor.close" : "deck_the_fir.decor.open")));
    }

    /** A step back, in the box's bottom left corner. */
    private void drawUndo(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int x, int y, int mouseX, int mouseY) {
        boolean can = !history.isEmpty();
        int down = button(graphics, x, y, BUTTON_W + 3, BUTTON_H, false, can, mouseX, mouseY, can ? () -> stepBack(at) : null,
                Component.translatable("deck_the_fir.decor.undo"));
        PanelArt.tint(1.0F, 1.0F, 1.0F, can ? 1.0F : 0.3F);
        PanelArt.sprite(graphics, PanelArt.ICONS, x + 3, y + 1 + down, 96, 0, 16, 16);
        PanelArt.tint(1.0F, 1.0F, 1.0F, 1.0F);
    }

    // --- The ready dresses ------------------------------------------------------------------------------------------------

    /** Six cards, each with a fir in that dress; the one under the cursor lights up, the one worn is framed in gold. */
    private void drawSets(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int x, int y0, int w, int y1, int mouseX, int mouseY, float time) {
        int cw = (w - 4) / 2;
        int rows = (PRESETS.size() + 1) / 2;
        int ch = Math.min(62, (y1 - y0 - (rows - 1) * 3) / rows);
        for (int i = 0; i < PRESETS.size(); i++) {
            Preset preset = PRESETS.get(i);
            int cx = x + i % 2 * (cw + 4);
            int cy = y0 + i / 2 * (ch + 3);
            boolean worn = preset.worn(at.decor());
            boolean over = over(mouseX, mouseY, cx, cy, cx + cw, cy + ch);
            int down = button(graphics, cx, cy, cw, ch, worn, true, mouseX, mouseY, worn ? null : () -> dressAll(at, preset),
                    Component.translatable("deck_the_fir.decor.preset." + preset.id()));
            drawDressed(graphics, preset, cx + (cw - 36) / 2, cy + (ch - 44) / 2 + down, time, over || worn);
            if (worn) {
                art.twinkle(graphics, cx + 4, cy + 4, 0.0F);
                art.twinkle(graphics, cx + cw - 12, cy + ch - 14, 0.9F);
            }
        }
    }

    private static void drawDressed(GuiGraphicsExtractor graphics, Preset preset, int x, int y, float time, boolean lit) {
        PanelArt.sprite(graphics, PanelArt.FIR, x, y, 0, 0, 36, 44);
        for (Decor.Piece piece : preset.pieces()) {
            int[] colours = piece.colors();
            switch (piece.kind()) {
                case GARLAND -> PanelArt.tinted(graphics, PanelArt.FIR, x, y, 36, 0, 36, 44, PanelArt.rgb(colours, 0), 1.0F, 1.0F);
                case BEADS -> PanelArt.tinted(graphics, PanelArt.FIR, x, y, 72, 0, 36, 44, PanelArt.rgb(colours, 0), 1.0F, 1.0F);
                case SNOW -> PanelArt.sprite(graphics, PanelArt.FIR, x, y, 144, 0, 36, 44);
                case RAIN -> {
                }
                case LIGHTS -> {
                    // The lights tier by tier, so several colours and the way they play show.
                    for (int row = 0; row < 11; row++) {
                        float on = lit ? DecorDraw.brightness(piece.mode(), row, time) : 0.8F;
                        PanelArt.tinted(graphics, PanelArt.FIR, x, y + row * 4, 108, row * 4, 36, 4, PanelArt.rgb(colours, row),
                                0.4F + 0.6F * on, 1.0F);
                    }
                }
            }
        }
    }

    // --- The page of a kind -----------------------------------------------------------------------------------------------

    private void drawKind(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Kind kind, Decor.Piece piece, int x, int y0, int w, int y1,
            int mouseX, int mouseY, float time) {
        if (piece == null) {
            drawEmpty(graphics, at, kind, x, y0, w, y1, mouseX, mouseY);
            return;
        }
        drawWorn(graphics, at, kind, piece, x, y0, mouseX, mouseY, time);
        int rows = (kind.styles > 1 ? 1 : 0) + (kind.shapes > 1 ? 1 : 0) + (kind.modes > 1 ? 1 : 0) + 1;
        // Many rows: the colours lie under them and the fir, over the whole width; few: under the rows, beside the fir.
        boolean wide = rows > 3;
        int columns = wide ? 8 : 6;
        int lines = kind.coloured() ? (Decor.PALETTE.length + columns - 1) / columns : 0;
        int top = y0 + BUTTON_H + 4;
        int floor = y1 - BUTTON_H - 2;
        int needed = rows * (CAPTION + BUTTON_H + GAP) + (lines > 0 ? CAPTION + lines * SWATCH_Y : 0);
        // A low screen: the names of the rows go first.
        int caption = top + needed > floor ? 0 : CAPTION;
        int y = top;
        if (kind.styles > 1) {
            caption(graphics, kind == Decor.Kind.RAIN ? "length" : "pattern", x, y, caption);
            y += caption;
            for (int s = 0; s < kind.styles; s++) {
                int bx = x + s * PITCH;
                Decor.Piece next = piece.look(s, piece.shape(), piece.mode(), piece.amount(), piece.colors());
                int down = choice(graphics, at, bx, y, piece.style() == s, next, mouseX, mouseY, kind.id + ".style." + s);
                PanelArt.smallFir(graphics, bx + 2, y + 1 + down, kind == Decor.Kind.RAIN ? 5 + s : 1 + s,
                        Decor.PALETTE[kind == Decor.Kind.RAIN ? Decor.SILVER : Decor.GOLD]);
            }
            y += BUTTON_H + GAP;
        }
        if (kind.shapes > 1) {
            caption(graphics, "bulbs", x, y, caption);
            y += caption;
            for (int s = 0; s < kind.shapes; s++) {
                int bx = x + s * PITCH;
                Decor.Piece next = piece.look(piece.style(), s, piece.mode(), piece.amount(), piece.colors());
                int down = choice(graphics, at, bx, y, piece.shape() == s, next, mouseX, mouseY, "lights.shape." + s);
                PanelArt.bulb(graphics, bx + 6, y + 4 + down, s, PanelArt.rgb(piece.colors(), s), 0.75F);
            }
            y += BUTTON_H + GAP;
        }
        if (kind.modes > 1) {
            caption(graphics, "glow", x, y, caption);
            y += caption;
            for (int m = 0; m < kind.modes; m++) {
                int bx = x + m * PITCH;
                Decor.Piece next = piece.look(piece.style(), piece.shape(), m, piece.amount(), piece.colors());
                int down = choice(graphics, at, bx, y, piece.mode() == m, next, mouseX, mouseY, "lights.mode." + m);
                for (int i = 0; i < 3; i++) {
                    float on = DecorDraw.brightness(m, i, time);
                    PanelArt.bit(graphics, Decor.Kind.LIGHTS, bx + 1 + i * 6, y + 5 + i % 2 * 3 + down, PanelArt.rgb(piece.colors(), i),
                            0.25F + 0.95F * on);
                }
            }
            y += BUTTON_H + GAP;
        }
        caption(graphics, "amount", x, y, caption);
        y += caption;
        for (int a = 1; a <= 3; a++) {
            int bx = x + (a - 1) * PITCH;
            Decor.Piece next = piece.look(piece.style(), piece.shape(), piece.mode(), a, piece.colors());
            int down = choice(graphics, at, bx, y, piece.amount() == a, next, mouseX, mouseY, "amount." + a);
            for (int i = 0; i < a; i++) {
                // One in the middle, two side by side, three in a pyramid.
                int px = bx + 7 + (a == 1 ? 0 : a == 2 ? i * 6 - 3 : i == 0 ? 0 : i * 6 - 9);
                int py = y + 6 + (a == 3 ? i == 0 ? -3 : 3 : 0);
                PanelArt.bit(graphics, kind, px, py + down, PanelArt.rgb(piece.colors(), i), 1.0F);
            }
        }
        y += BUTTON_H + GAP;
        int firBottom = y - GAP;
        if (lines > 0) {
            caption(graphics, "colours", x, y, caption);
            y += caption;
            drawColours(graphics, at, piece, x, y, columns, 16, mouseX, mouseY);
        }
        int fx = x + w - BAND_W + 2;
        Component where = Component.translatable("deck_the_fir.decor.row.where");
        caption(graphics, "where", Math.min(fx, x + w - Minecraft.getInstance().font.width(where)), top, caption);
        drawBand(graphics, at, piece, fx, top + caption, wide ? firBottom : floor, mouseX, mouseY,
                tierCount(at));
        drawTakeOff(graphics, at, piece, x + w, y1 - BUTTON_H, mouseX, mouseY);
    }

    /** The name of a row of buttons, where there is room for it. */
    private static void caption(GuiGraphicsExtractor graphics, String key, int x, int y, int room) {
        if (room > 0) {
            graphics.text(Minecraft.getInstance().font, Component.translatable("deck_the_fir.decor.row." + key), x, y, 0xFFC9D8B4, true);
        }
    }

    /** One of a row of choices: what the decoration would become; returns how far it is pressed in. */
    private int choice(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, int x, int y, boolean now, Decor.Piece next, int mouseX, int mouseY,
            String key) {
        return button(graphics, x, y, BUTTON_W, BUTTON_H, now, true, mouseX, mouseY, now ? null : () -> change(at, next),
                Component.translatable("deck_the_fir.decor." + key));
    }

    /** None of the kind on the tree yet: one big button that hangs the first. */
    private void drawEmpty(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Kind kind, int x, int y0, int w, int y1, int mouseX, int mouseY) {
        boolean can = at.decor().canAdd(kind);
        int bw = 96;
        int bh = 72;
        int bx = x + (w - bw) / 2;
        int by = y0 + (y1 - BUTTON_H - y0 - bh) / 2;
        int down = button(graphics, bx, by, bw, bh, false, can, mouseX, mouseY, can ? () -> add(at, kind) : null,
                Component.translatable(can ? "deck_the_fir.decor.add." + kind.id : "deck_the_fir.decor.add.full"));
        graphics.pose().pushMatrix();
        graphics.pose().translate(bx + bw / 2.0F - 24.0F, by + 5.0F + down);
        graphics.pose().scale(3.0F, 3.0F);
        PanelArt.tint(1.0F, 1.0F, 1.0F, can ? 1.0F : 0.35F);
        PanelArt.sprite(graphics, PanelArt.ICONS, 0, 0, page * 16, 0, 16, 16);
        PanelArt.tint(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.pose().popMatrix();
        Font font = Minecraft.getInstance().font;
        Component hang = Component.translatable("deck_the_fir.decor.hang");
        graphics.text(font, hang, bx + (bw - font.width(hang)) / 2, by + bh - 14 + down, can ? CREAM : 0xFF6E6250, true);
        if (can) {
            art.twinkle(graphics, bx + 8, by + 8, 0.0F);
            art.twinkle(graphics, bx + bw - 16, by + 34, 0.7F);
        }
    }

    /** What of the kind the tree wears: a button each, the chosen one framed in gold, and a plus at the end for one more. */
    private void drawWorn(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Kind kind, Decor.Piece piece, int x, int y, int mouseX,
            int mouseY, float time) {
        List<Decor.Piece> worn = at.decor().pieces().stream().filter(p -> p.kind() == kind).toList();
        first = Math.clamp(first, 0, Math.max(0, worn.size() - SHOWN));
        int bx = x;
        for (int i = first; i < Math.min(worn.size(), first + SHOWN); i++) {
            Decor.Piece each = worn.get(i);
            boolean here = each.id() == piece.id();
            if (over(mouseX, mouseY, bx, y, bx + PITCH, y + BUTTON_H)) {
                pointed = each.id();
            }
            MutableComponent name = Component.translatable("deck_the_fir.decor." + kind.id);
            if (kind.styles > 1) {
                name.append(": ").append(Component.translatable("deck_the_fir.decor." + kind.id + ".style." + each.style()));
            }
            int down = button(graphics, bx, y, PITCH, BUTTON_H, here, true, mouseX, mouseY, here ? null : () -> {
                chosen = each.id();
                click(1.15F);
            }, name);
            for (int b = 0; b < 3; b++) {
                float on = kind == Decor.Kind.LIGHTS ? 0.5F + 0.6F * DecorDraw.brightness(each.mode(), b, time) : 1.0F;
                PanelArt.bit(graphics, kind, bx + 1 + b * 6, y + 5 + b % 2 * 3 + down, PanelArt.rgb(each.colors(), b), on);
            }
            bx += PITCH + 2;
        }
        if (kind.single()) {
            return;
        }
        // More of them than the row shows: an arrow where they go on.
        if (first > 0) {
            PanelArt.sprite(graphics, PanelArt.ICONS, x - 6, y + 5, 16, 17, 5, 9);
        }
        if (first + SHOWN < worn.size()) {
            PanelArt.sprite(graphics, PanelArt.ICONS, bx - 3, y + 5, 24, 17, 5, 9);
        }
        boolean can = at.decor().canAdd(kind);
        int down = button(graphics, bx, y, PITCH, BUTTON_H, false, can, mouseX, mouseY, can ? () -> {
            add(at, kind);
            first = Integer.MAX_VALUE - SHOWN;
        } : null, Component.translatable(can ? "deck_the_fir.decor.add." + kind.id : "deck_the_fir.decor.add.full"));
        PanelArt.tint(1.0F, 1.0F, 1.0F, can ? 1.0F : 0.3F);
        PanelArt.sprite(graphics, PanelArt.ICONS, bx + 2, y + 1 + down, 0, 16, 16, 16);
        PanelArt.tint(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Takes the chosen decoration off, in the box's bottom right corner, up to {@code right}. */
    private void drawTakeOff(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Piece piece, int right, int y, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        Component name = Component.translatable("deck_the_fir.decor.take_off");
        int w = font.width(name) + 25;
        int x = right - w;
        if (over(mouseX, mouseY, x, y, right, y + BUTTON_H)) {
            pointed = piece.id();
        }
        int down = button(graphics, x, y, w, BUTTON_H, false, true, mouseX, mouseY, () -> takeOff(at, piece), null);
        PanelArt.sprite(graphics, PanelArt.ICONS, x + 2, y + 1 + down, 112, 0, 16, 16);
        graphics.text(font, name, x + 19, y + 5 + down, CREAM, true);
    }

    /**
     * A button with what it does; under the cursor it lights up, pressed it sinks for a moment. Returns how far (pixels) it is
     * pressed in now, for what is drawn on it. A chosen one, or one that is off, has no action.
     */
    private int button(GuiGraphicsExtractor graphics, int x, int y, int w, int h, boolean now, boolean can, int mouseX, int mouseY, Runnable action,
            Component name) {
        boolean over = over(mouseX, mouseY, x, y, x + w, y + h);
        boolean pressed = pressX >= x && pressX < x + w && pressY >= y && pressY < y + h
                && System.nanoTime() - pressedAt < PRESS_SECONDS * 1.0E9F;
        int state = now ? PanelArt.CHOSEN : !can ? PanelArt.OFF : over && !pressed ? PanelArt.HOVER : PanelArt.NORMAL;
        int down = pressed ? 1 : 0;
        PanelArt.button(graphics, x, y + down, w, h - down, state);
        hits.add(new Hit(x, y, x + w, y + h, action, name));
        return down;
    }

    private static boolean over(int mouseX, int mouseY, int x0, int y0, int x1, int y1) {
        return mouseX >= x0 && mouseX < x1 && mouseY >= y0 && mouseY < y1;
    }

    /** The palette as baubles: the chosen ones ringed in gold; a click adds a colour (four at most) or takes it out. */
    private void drawColours(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Piece piece, int x, int y, int columns, int pitch,
            int mouseX, int mouseY) {
        for (int i = 0; i < Decor.PALETTE.length; i++) {
            int colour = i;
            int sx = x + i % columns * pitch;
            int sy = y + i / columns * SWATCH_Y;
            boolean worn = indexOf(piece.colors(), i) >= 0;
            boolean over = over(mouseX, mouseY, sx, sy, sx + 13, sy + SWATCH_Y);
            int lift = over && !worn ? -1 : 0;
            PanelArt.tinted(graphics, PanelArt.ICONS, sx, sy + lift, 0, 33, 13, 13, Decor.PALETTE[i], over || worn ? 1.15F : 0.95F, 1.0F);
            PanelArt.sprite(graphics, PanelArt.ICONS, sx, sy - 1 + lift, 16, 32, 13, 2);
            if (worn) {
                PanelArt.sprite(graphics, PanelArt.ICONS, sx, sy, 32, 33, 13, 13);
            }
            hits.add(new Hit(sx, sy, sx + 13, sy + SWATCH_Y, () -> pick(at, piece, colour), Component.translatable("deck_the_fir.colour." + colour)));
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
        if (piece == null || !pointerHeld && !leftDown()) {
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

    /** The screen height of tier {@code i} (0 the lowest) on the fir from {@code y0} (its star) to {@code y1}. */
    private static int tierY(int i, int tiers, int y0, int y1) {
        int top = y0 + 13;
        int bottom = y1 - 9;
        return tiers <= 1 ? bottom : bottom - i * (bottom - top) / (tiers - 1);
    }

    /**
     * A fir of the tree's own tiers, the ones the decoration covers green and dotted in its colours, the others dark; two gold
     * pointers at the ends of the band. A press moves the nearer end to the tier under the cursor, and a drag goes on moving
     * it; the star on top takes the whole tree again.
     */
    private void drawBand(GuiGraphicsExtractor graphics, FirTreeBlockEntity at, Decor.Piece piece, int x, int y0, int y1, int mouseX, int mouseY,
            int tiers) {
        int cx = x + BAND_W / 2 + 2;
        int low = Math.min(lowTier(piece, tiers), highTier(piece, tiers));
        int high = Math.max(lowTier(piece, tiers), highTier(piece, tiers));
        if (over(mouseX, mouseY, x - 4, y0, x + BAND_W, y1)) {
            pointed = piece.id();
        }
        graphics.fill(cx - 1, tierY(0, tiers, y0, y1) + 3, cx + 2, y1, 0xFF54331D);
        graphics.fill(cx - 1, tierY(0, tiers, y0, y1) + 3, cx, y1, 0xFF8D5C35);
        // The tiers from the lowest up, each lying over the one below.
        int step = tiers <= 1 ? 12 : Math.max(6, tierY(0, tiers, y0, y1) - tierY(1, tiers, y0, y1));
        int boughs = Math.max(1, step / 3);
        for (int i = 0; i < tiers; i++) {
            int ty = tierY(i, tiers, y0, y1) - 4;
            int half = 5 + (BAND_W / 2 - 7) * (tiers - 1 - i) / Math.max(1, tiers - 1);
            boolean in = i >= low && i <= high;
            float bright = in ? 1.0F : 0.4F;
            PanelArt.tint(bright, bright, in ? 1.0F : 0.5F, 1.0F);
            // A tier is a few boughs, each shorter than the one under it; the sprite's two ends are cut off at the trunk.
            for (int b = 0; b < boughs; b++) {
                int reach = Math.max(4, half - half * b * 2 / (boughs * 5));
                int by = ty - b * step / boughs;
                if (by < y0 + 7) {
                    break;
                }
                PanelArt.sprite(graphics, PanelArt.TRIM, cx - reach, by, 64, 20, reach, 10);
                PanelArt.sprite(graphics, PanelArt.TRIM, cx, by, 96 - reach, 20, reach, 10);
            }
            PanelArt.tint(1.0F, 1.0F, 1.0F, 1.0F);
            if (in) {
                for (int d = -1; d <= 1; d++) {
                    int dot = piece.kind() == Decor.Kind.SNOW ? SNOW : 0xFF000000 | PanelArt.rgb(piece.colors(), i + d + 1);
                    int dx = cx - 1 + d * (half * 2 / 3);
                    int dy = ty + (d == 0 ? 5 : 6);
                    graphics.fill(dx, dy, dx + 2, dy + 2, dot);
                }
            }
        }
        // The band between its two pointers.
        int top = tierY(high, tiers, y0, y1);
        int bottom = tierY(low, tiers, y0, y1);
        graphics.fill(x, top, x + 1, bottom + 1, GOLD_DIM);
        PanelArt.sprite(graphics, PanelArt.ICONS, x - 4, bottom - 3, 32, 17, 8, 7);
        PanelArt.sprite(graphics, PanelArt.ICONS, x - 4, top - 3, 32, 17, 8, 7);
        boolean whole = piece.whole();
        boolean overStar = over(mouseX, mouseY, cx - 6, y0, cx + 6, y0 + 10);
        float bright = whole ? 1.0F : overStar ? 0.85F : 0.45F;
        PanelArt.tint(bright, bright, bright, 1.0F);
        PanelArt.sprite(graphics, PanelArt.ICONS, cx - 4, y0, 112, 16, 9, 9);
        PanelArt.tint(1.0F, 1.0F, 1.0F, 1.0F);
        hits.add(new Hit(cx - 6, y0, cx + 6, y0 + 10, whole ? null : () -> change(at, piece.band(0, Decor.WHOLE)),
                Component.translatable("deck_the_fir.decor.whole")));
        hits.add(new Hit(x - 4, y0 + 10, x + BAND_W, y1, () -> pressBand(at, piece, mouseY, tiers, y0, y1),
                Component.translatable("deck_the_fir.decor.where")));
    }

    /** The name of what is under the cursor, beside it. */
    private static void drawName(GuiGraphicsExtractor graphics, Component name, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        int w = font.width(name) + 10;
        int x = Math.max(2, mouseX - w - 6);
        int y = Math.max(2, mouseY - 7);
        graphics.nextStratum();
        graphics.fill(x + 1, y, x + w - 1, y + 14, 0xF02A170D);
        graphics.fill(x, y + 1, x + w, y + 13, 0xF02A170D);
        graphics.fill(x + 1, y, x + w - 1, y + 1, GOLD_DIM);
        graphics.fill(x + 1, y + 13, x + w - 1, y + 14, GOLD_DIM);
        graphics.text(font, name, x + 5, y + 3, CREAM, false);
    }
}
