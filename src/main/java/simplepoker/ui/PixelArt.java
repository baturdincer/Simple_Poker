package simplepoker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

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
        g.setColor(shadow);
        drawText(g, text, x + offset, y + offset, font);
        g.setColor(color);
        drawText(g, text, x, y, font);
    }

    /** Centres {@code text} horizontally on {@code cx}. */
    public static void centeredShadowText(Graphics2D g, String text, int cx, int y, Font font, Color color, Color shadow, int offset) {
        shadowText(g, text, cx - textWidth(g, text, font) / 2, y, font, color, shadow, offset);
    }

    /**
     * Draws text in {@code font}, switching to a symbol-capable font only for the characters
     * the font lacks (Ink Free has no ♠ ♥ ♦ ♣), so the rest keeps the Ink Free look.
     */
    public static void drawText(Graphics2D g, String text, int x, int y, Font font) {
        int cx = x;
        for (String[] run : runs(text, font)) {
            Font f = run[1] == null ? font : fallback(font);
            g.setFont(f);
            g.drawString(run[0], cx, y);
            cx += g.getFontMetrics(f).stringWidth(run[0]);
        }
        g.setFont(font);
    }

    public static int textWidth(Graphics2D g, String text, Font font) {
        int w = 0;
        for (String[] run : runs(text, font)) {
            Font f = run[1] == null ? font : fallback(font);
            w += g.getFontMetrics(f).stringWidth(run[0]);
        }
        return w;
    }

    /** Splits text into runs: {text, null} for the main font, {text, "x"} for the fallback. */
    private static List<String[]> runs(String text, Font font) {
        List<String[]> runs = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            boolean ok = font.canDisplay(text.codePointAt(i));
            int j = i;
            while (j < text.length() && font.canDisplay(text.codePointAt(j)) == ok) {
                j += Character.charCount(text.codePointAt(j));
            }
            runs.add(new String[] {text.substring(i, j), ok ? null : "x"});
            i = j;
        }
        return runs;
    }

    private static Font fallback(Font font) {
        return new Font(Font.DIALOG, Font.BOLD, 1).deriveFont(font.getSize2D() * 0.85f);
    }
}
