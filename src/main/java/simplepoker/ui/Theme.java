package simplepoker.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;

/**
 * Colours and fonts of the original SimplePoker look: the green table, the yellow
 * "Ink Free" headline and the three colours of the pixel-art card sprites.
 */
public final class Theme {
    // Original 1.0 palette
    public static final Color FELT = new Color(0x3ED264);     // Gui.paint background
    public static final Color GOLD = Color.YELLOW;            // Gui.paint headline
    public static final Color INK = new Color(0x313131);      // card sprites: black suits
    public static final Color CARD_RED = new Color(0xF65252); // card sprites: red suits
    public static final Color PAPER = Color.WHITE;            // card sprites: card face

    // Shades derived from the felt for panels, rails and shadows
    public static final Color FELT_DARK = new Color(0x2FA94F);
    public static final Color FELT_DEEP = new Color(0x22803B);
    public static final Color GOLD_DARK = new Color(0xB89A00);
    public static final Color SHADOW = new Color(0, 0, 0, 90);

    private static final String FONT_NAME = pickFont();

    private Theme() {
    }

    /** "Ink Free" bold, the 1.0 headline font (falls back to Dialog if it is missing). */
    public static Font font(float size) {
        return new Font(FONT_NAME, Font.BOLD, 1).deriveFont(size);
    }

    /** A font that can render text with suit symbols (♠ ♥ ♦ ♣). */
    public static Font fontFor(String text, float size) {
        Font f = font(size);
        if (f.canDisplayUpTo(text) == -1) {
            return f;
        }
        return new Font(Font.DIALOG, Font.BOLD, 1).deriveFont(size);
    }

    private static String pickFont() {
        String[] names = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        return Arrays.asList(names).contains("Ink Free") ? "Ink Free" : Font.DIALOG;
    }
}
