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
