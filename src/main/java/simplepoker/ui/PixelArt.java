package simplepoker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

/** Small drawing helpers that keep everything on a hard-edged pixel grid. */
public final class PixelArt {
    private PixelArt() {
    }

    /**
     * Fills a rectangle with notched corners (the corner pixel block is cut away), the
     * typical rounded look of pixel-art panels and buttons.
     */
    public static void notchedRect(Graphics2D g, int x, int y, int w, int h, int px, Color fill) {
        g.setColor(fill);
        g.fillRect(x + px, y, w - 2 * px, h);
        g.fillRect(x, y + px, w, h - 2 * px);
    }

    /** A notched frame of the given thickness ({@code px} is both the notch and line size). */
    public static void notchedFrame(Graphics2D g, int x, int y, int w, int h, int px, Color color) {
        g.setColor(color);
        g.fillRect(x + px, y, w - 2 * px, px);              // top
        g.fillRect(x + px, y + h - px, w - 2 * px, px);     // bottom
        g.fillRect(x, y + px, px, h - 2 * px);              // left
        g.fillRect(x + w - px, y + px, px, h - 2 * px);     // right
    }

    /** A panel: dark outline, filled body and a lighter top highlight row. */
    public static void panel(Graphics2D g, int x, int y, int w, int h, int px, Color body, Color outline) {
        notchedRect(g, x, y, w, h, px, outline);
        notchedRect(g, x + px, y + px, w - 2 * px, h - 2 * px, px, body);
    }

    /** A roughly round disc of {@code cells}×{@code cells} pixel blocks of size {@code px}. */
    public static void disc(Graphics2D g, int x, int y, int cells, int px, Color color) {
        g.setColor(color);
        for (int r = 0; r < cells; r++) {
            int inset;
            if (r == 0 || r == cells - 1) {
                inset = cells >= 8 ? 2 : 1;
            } else if ((r == 1 || r == cells - 2) && cells >= 8) {
                inset = 1;
            } else {
                inset = 0;
            }
            g.fillRect(x + inset * px, y + r * px, (cells - 2 * inset) * px, px);
        }
    }

    /** A poker chip, 8×8 pixel blocks: dark rim, coloured body, white centre. */
    public static void chip(Graphics2D g, int x, int y, int px, Color color) {
        disc(g, x, y, 8, px, Theme.INK);
        disc(g, x + px, y + px, 6, px, color);
        g.setColor(Theme.PAPER);
        g.fillRect(x + 3 * px, y + 3 * px, 2 * px, 2 * px);
        g.fillRect(x + 3 * px, y + px, 2 * px, px / 2 + 1);
        g.fillRect(x + 3 * px, y + 7 * px - (px / 2 + 1), 2 * px, px / 2 + 1);
    }

    /** A small stack of chips; taller for bigger amounts. Returns the stack height. */
    public static int chipStack(Graphics2D g, int x, int bottomY, int px, int amount) {
        int chips = Math.max(1, Math.min(5, 1 + amount / 100));
        int step = px * 2;
        for (int i = 0; i < chips; i++) {
            chip(g, x, bottomY - 8 * px - i * step, px, i % 2 == 0 ? Theme.CARD_RED : Theme.GOLD_DARK);
        }
        return 8 * px + (chips - 1) * step;
    }

    /** Text with a hard one-step drop shadow, like retro game titles. */
    public static void shadowText(Graphics2D g, String text, int x, int y, Font font, Color color, Color shadow, int offset) {
        g.setFont(font);
        g.setColor(shadow);
        g.drawString(text, x + offset, y + offset);
        g.setColor(color);
        g.drawString(text, x, y);
    }

    /** Centres {@code text} horizontally on {@code cx}. */
    public static void centeredShadowText(Graphics2D g, String text, int cx, int y, Font font, Color color, Color shadow, int offset) {
        FontMetrics fm = g.getFontMetrics(font);
        shadowText(g, text, cx - fm.stringWidth(text) / 2, y, font, color, shadow, offset);
    }
}
