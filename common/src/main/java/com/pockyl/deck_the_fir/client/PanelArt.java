package com.pockyl.deck_the_fir.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import com.pockyl.deck_the_fir.DeckTheFir;
import com.pockyl.deck_the_fir.tree.Decor;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * How the dressing box looks: its sprites ({@code textures/gui/dressing}) and what lives on it by itself: the fir garland with
 * its lights under the snowy top beam, the bells, the bauble on a thread, the snow falling inside, the sparks of a click. The
 * garland, the bells and the bauble hang on one spring: the box sliding in or out sets them swinging. They swing by whole
 * pixels, a row or a few columns at a time, so the pixels never leave the screen's grid.
 */
final class PanelArt {
    /** A texture of sprites, with its size in pixels. */
    record Sheet(Identifier id, int w, int h) {
        private static Sheet of(String name, int w, int h) {
            return new Sheet(DeckTheFir.id("textures/gui/dressing/" + name + ".png"), w, h);
        }
    }

    static final Sheet PANEL = Sheet.of("panel", 56, 56);
    static final Sheet BUTTONS = Sheet.of("buttons", 80, 44);
    static final Sheet ICONS = Sheet.of("icons", 128, 64);
    static final Sheet TRIM = Sheet.of("trim", 128, 64);
    static final Sheet FIR = Sheet.of("fir", 180, 44);

    /** The button states, as columns of {@link #BUTTONS}. */
    static final int NORMAL = 0;
    static final int HOVER = 1;
    static final int CHOSEN = 2;
    static final int OFF = 3;

    /** The bauble on its thread, from the ring at its top. */
    static final int BAUBLE_W = 19;
    static final int BAUBLE_H = 24;
    private static final int SWAG = 48;
    private static final int[] BULB_X = {8, 24, 39};
    private static final int[] BULB_Y = {9, 12, 9};
    private static final int FLAKES = 9;
    private static final int MAX_SPARKS = 48;

    /** A spark of a click: where it is, where it flies, how old it is (seconds). */
    private static final class Spark {
        private float x;
        private float y;
        private float vx;
        private float vy;
        private float age;
        private float life;
    }

    private final Random random = new Random();
    private final List<Spark> sparks = new ArrayList<>();
    /** How far what hangs is off its rest, in pixels at the bauble, and how fast it moves. */
    private float swing;
    private float speed;
    /** Set by a click on another page, dies out: the garland's lights flash. */
    private float flash;
    private float time;

    void tick(float dt, float time) {
        this.time = time;
        speed += (-38.0F * swing - 2.2F * speed) * dt;
        swing = Mth.clamp(swing + speed * dt, -9.0F, 9.0F);
        flash = Math.max(0.0F, flash - dt * 1.6F);
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark spark = sparks.get(i);
            spark.age += dt;
            if (spark.age >= spark.life) {
                sparks.remove(i);
                continue;
            }
            spark.x += spark.vx * dt;
            spark.y += spark.vy * dt;
            spark.vy += 70.0F * dt;
        }
    }

    /** Sets what hangs swinging, as a pull of {@code push} pixels a second. */
    void pull(float push) {
        speed += push;
    }

    void flash() {
        flash = 1.0F;
    }

    /** A handful of gold sparks at a point of the screen. */
    void burst(double x, double y) {
        for (int i = 0; i < 7 && sparks.size() < MAX_SPARKS; i++) {
            Spark spark = new Spark();
            double turn = random.nextFloat() * Math.PI * 2.0;
            float fast = 14.0F + random.nextFloat() * 34.0F;
            spark.x = (float) x;
            spark.y = (float) y;
            spark.vx = (float) Math.cos(turn) * fast;
            spark.vy = (float) Math.sin(turn) * fast - 18.0F;
            spark.life = 0.3F + random.nextFloat() * 0.35F;
            sparks.add(spark);
        }
    }

    // --- Sprites ----------------------------------------------------------------------------------------------------------

    /** The colour the sprites that follow are drawn in (white: as they are), and what it is over full brightness. */
    private static int colour = -1;
    private static int over;

    /** Draws the sprites that follow times a colour; all ones for as they are. */
    static void tint(float r, float g, float b, float a) {
        colour = ARGB.colorFromFloat(a, Math.min(1.0F, r), Math.min(1.0F, g), Math.min(1.0F, b));
        // Nearly no alpha of its own: what is left of it only adds to what is there.
        over = r > 1.0F || g > 1.0F || b > 1.0F ? ARGB.colorFromFloat(0.02F, Math.max(0.0F, Math.min(2.0F, r) - 1.0F) * a,
                Math.max(0.0F, Math.min(2.0F, g) - 1.0F) * a, Math.max(0.0F, Math.min(2.0F, b) - 1.0F) * a) : 0;
    }

    static void sprite(GuiGraphicsExtractor graphics, Sheet sheet, int x, int y, int u, int v, int w, int h) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, sheet.id(), x, y, u, v, w, h, sheet.w(), sheet.h(), colour);
        if (over != 0) {
            graphics.blit(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, sheet.id(), x, y, u, v, w, h, sheet.w(), sheet.h(), over);
        }
    }

    /** A grey sprite in a colour (0xRRGGBB), {@code bright} of it and {@code alpha} of the sprite's own. */
    static void tinted(GuiGraphicsExtractor graphics, Sheet sheet, int x, int y, int u, int v, int w, int h, int rgb, float bright, float alpha) {
        tint((rgb >> 16 & 0xFF) / 255.0F * bright, (rgb >> 8 & 0xFF) / 255.0F * bright, (rgb & 0xFF) / 255.0F * bright, alpha);
        sprite(graphics, sheet, x, y, u, v, w, h);
        tint(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** A sprite with corners of {@code b} pixels, its edges and middle laid again and again over {@code w} x {@code h}. */
    static void nine(GuiGraphicsExtractor graphics, Sheet sheet, int x, int y, int w, int h, int u, int v, int sw, int sh, int b) {
        int mw = sw - b * 2;
        int mh = sh - b * 2;
        sprite(graphics, sheet, x, y, u, v, b, b);
        sprite(graphics, sheet, x + w - b, y, u + sw - b, v, b, b);
        sprite(graphics, sheet, x, y + h - b, u, v + sh - b, b, b);
        sprite(graphics, sheet, x + w - b, y + h - b, u + sw - b, v + sh - b, b, b);
        tile(graphics, sheet, x + b, y, w - b * 2, b, u + b, v, mw, b);
        tile(graphics, sheet, x + b, y + h - b, w - b * 2, b, u + b, v + sh - b, mw, b);
        tile(graphics, sheet, x, y + b, b, h - b * 2, u, v + b, b, mh);
        tile(graphics, sheet, x + w - b, y + b, b, h - b * 2, u + sw - b, v + b, b, mh);
        tile(graphics, sheet, x + b, y + b, w - b * 2, h - b * 2, u + b, v + b, mw, mh);
    }

    private static void tile(GuiGraphicsExtractor graphics, Sheet sheet, int x, int y, int w, int h, int u, int v, int tw, int th) {
        for (int dy = 0; dy < h; dy += th) {
            for (int dx = 0; dx < w; dx += tw) {
                sprite(graphics, sheet, x + dx, y + dy, u, v, Math.min(tw, w - dx), Math.min(th, h - dy));
            }
        }
    }

    /** A wooden button of any size, in one of its states. */
    static void button(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int state) {
        nine(graphics, BUTTONS, x, y, w, h, state * 20, 0, 20, 18, 3);
    }

    static int rgb(int[] colours, int i) {
        return Decor.PALETTE[colours[Math.floorMod(i, colours.length)]];
    }

    /** A light bulb 7 x 9 in a shape of {@link Decor}, its socket over it. */
    static void bulb(GuiGraphicsExtractor graphics, int x, int y, int shape, int rgb, float bright) {
        int u = shape == Decor.CONE ? 64 : shape == Decor.TINY ? 72 : 48;
        tinted(graphics, ICONS, x, y, u, 32, 7, 9, rgb, 0.45F + 0.75F * bright, 1.0F);
        if (shape != Decor.TINY) {
            sprite(graphics, ICONS, x, y, 56, 32, 7, 2);
        }
    }

    /** One small piece of a kind, 5 x 5: a ball, a tuft of tinsel, strands, a flake. */
    static void bit(GuiGraphicsExtractor graphics, Decor.Kind kind, int x, int y, int rgb, float bright) {
        switch (kind) {
            case GARLAND -> tinted(graphics, ICONS, x, y, 88, 32, 5, 5, rgb, bright, 1.0F);
            case RAIN -> tinted(graphics, ICONS, x, y, 96, 32, 5, 6, rgb, bright, 1.0F);
            case SNOW -> sprite(graphics, ICONS, x, y, 72, 16, 5, 5);
            default -> tinted(graphics, ICONS, x, y, 80, 32, 5, 5, rgb, bright, 1.0F);
        }
    }

    /** A little fir, 16 x 16, with one of the ways a kind is laid over it ({@code mask}: 1 spiral, 2 swags, 3 strands...). */
    static void smallFir(GuiGraphicsExtractor graphics, int x, int y, int mask, int rgb) {
        sprite(graphics, ICONS, x, y, 0, 48, 16, 15);
        if (mask > 0) {
            tinted(graphics, ICONS, x, y, mask * 16, 48, 16, 15, rgb, 1.0F, 1.0F);
        }
    }

    // --- What lives on the box ----------------------------------------------------------------------------------------------

    /** Snow falling slowly over the cloth, behind everything. */
    void snowfall(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        for (int i = 0; i < FLAKES; i++) {
            float pace = 5.0F + (i * 37 % 11) * 0.7F;
            int fy = Math.floorMod(i * 61 + (int) (time * pace), h - 6);
            int fx = Math.floorMod(i * 53 + 9 + Math.round((float) Math.sin(time * 0.7F + i * 1.9F) * 4.0F), w - 6);
            tint(1.0F, 1.0F, 1.0F, 0.28F);
            if (i % 3 == 0) {
                sprite(graphics, ICONS, x + fx, y + fy, 72, 16, 5, 5);
            } else {
                sprite(graphics, ICONS, x + fx, y + fy, 80, 16, 3, 3);
            }
        }
        tint(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** The snow, the garland with its lights, the bows and the bells, over the box's top beam; {@code w} its width. */
    void top(GuiGraphicsExtractor graphics, int x, int y, int w, int[] colours, int shape, int mode) {
        for (int dx = 0; dx < w - 4; dx += 64) {
            sprite(graphics, TRIM, x + 2 + dx, y - 4, 0, 20, Math.min(64, w - 4 - dx), 10);
        }
        int gx = x + (w - SWAG * 3) / 2;
        int gy = y + 3;
        for (int s = 0; s < 3; s++) {
            for (int c = 0; c < SWAG; c += 4) {
                sprite(graphics, TRIM, gx + s * SWAG + c, gy + sway(s * SWAG + c), c, 0, 4, 16);
            }
        }
        for (int s = 0; s < 3; s++) {
            for (int b = 0; b < BULB_X.length; b++) {
                int i = s * BULB_X.length + b;
                int at = s * SWAG + BULB_X[b];
                int bx = gx + at - 3 + Math.round(swing * 0.2F);
                int by = gy + BULB_Y[b] + sway(at);
                int rgb = rgb(colours, i);
                float on = Math.min(1.0F, DecorDraw.brightness(mode, i, time) + flash);
                if (on > 0.25F) {
                    tinted(graphics, ICONS, bx - 4, by - 2, 96, 16, 15, 15, rgb, 1.0F, 0.55F * on + 0.4F * flash);
                }
                bulb(graphics, bx, by, shape, rgb, on);
            }
        }
        bell(graphics, gx + SWAG - 5, gy + 5, 0.0F);
        bell(graphics, gx + SWAG * 2 - 6, gy + 5, 1.7F);
        sprite(graphics, TRIM, x - 5, y - 6, 48, 0, 27, 20);
        sprite(graphics, TRIM, x + w - 23, y - 6, 48, 0, 27, 20);
    }

    private int sway(int at) {
        return Math.round((float) Math.sin(time * 1.2F + at * 0.045F) * 0.7F + swing * 0.12F * (float) Math.sin(at * 0.065F));
    }

    private void bell(GuiGraphicsExtractor graphics, int x, int y, float late) {
        float off = swing * 0.5F + (float) Math.sin(time * 1.7F + late) * 0.8F;
        for (int row = 0; row < 13; row++) {
            sprite(graphics, TRIM, x + Math.round(off * row / 12.0F), y + row, 80, row, 11, 1);
        }
    }

    void holly(GuiGraphicsExtractor graphics, int x, int y) {
        sprite(graphics, TRIM, x, y, 97, 2, 21, 12);
    }

    /** The bauble that opens and shuts the box, on a gold thread from {@code from} down to {@code y}; {@code x} its left edge. */
    void bauble(GuiGraphicsExtractor graphics, int x, int from, int y, boolean over, boolean glint) {
        float idle = (float) Math.sin(time * 1.1F) * 1.2F;
        float off = swing + idle;
        int length = Math.max(1, y + 1 - from);
        for (int dy = 0; dy < length; dy += 6) {
            int tx = x + 9 + Math.round(off * dy / length);
            graphics.fill(tx, from + dy, tx + 1, Math.min(y + 1, from + dy + 6), 0xFFC9983A);
        }
        int bx = x + Math.round(off);
        if (over) {
            tint(1.0F, 0.9F, 0.55F, 0.8F);
            sprite(graphics, ICONS, bx + 2, y + 7, 96, 16, 15, 15);
            tint(1.18F, 1.18F, 1.18F, 1.0F);
        }
        sprite(graphics, TRIM, bx, y, 0, 34, BAUBLE_W, BAUBLE_H);
        tint(1.0F, 1.0F, 1.0F, 1.0F);
        if (glint) {
            twinkle(graphics, bx + 1, y + 6, 0.0F);
            twinkle(graphics, bx + 11, y + 14, 0.9F);
        }
    }

    /** A spark that comes and goes at a place, now and then. */
    void twinkle(GuiGraphicsExtractor graphics, int x, int y, float late) {
        float beat = (time + late) % 1.8F / 0.6F;
        if (beat < 1.0F) {
            star(graphics, x, y, beat);
        }
    }

    private static void star(GuiGraphicsExtractor graphics, int x, int y, float share) {
        int frame = share < 0.25F ? 0 : share < 0.45F ? 1 : share < 0.7F ? 2 : share < 0.88F ? 1 : 0;
        sprite(graphics, ICONS, x, y, 48 + frame * 8, 16, 7, 7);
    }

    void sparks(GuiGraphicsExtractor graphics) {
        for (Spark spark : sparks) {
            star(graphics, Math.round(spark.x) - 3, Math.round(spark.y) - 3, 0.5F + 0.5F * spark.age / spark.life);
        }
    }
}
