package simplepoker.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** The program icon (window, taskbar, Alt+Tab): two pixel-art aces on the felt, drawn on a 32x32 grid. */
public final class AppIcon {
    private static final int GRID = 32;
    private static final String[] SPADE = {
        "....#....",
        "...###...",
        "..#####..",
        ".#######.",
        "#########",
        "#########",
        ".##.#.##.",
        "....#....",
        "...###...",
    };
    private static final String[] HEART = {
        ".##.##.",
        "#######",
        "#######",
        ".#####.",
        "..###..",
        "...#...",
    };

    private static final String[] ACE = {
        ".#.",
        "#.#",
        "###",
        "#.#",
        "#.#",
    };

    private AppIcon() {
    }

    /** The icon in the sizes Windows asks for. */
    public static List<Image> images() {
        BufferedImage base = draw();
        List<Image> images = new ArrayList<>();
        for (int size : new int[] {16, 32, 48, 64, 128, 256}) {
            BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(base, 0, 0, size, size, null);
            g.dispose();
            images.add(scaled);
        }
        return images;
    }

    private static BufferedImage draw() {
        BufferedImage image = new BufferedImage(GRID, GRID, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        PixelArt.panel(g, 0, 0, GRID, GRID, 2, Theme.FELT, Theme.INK);
        PixelArt.panel(g, 4, 4, 17, 21, 1, Theme.PAPER, Theme.INK);   // ace of hearts behind
        bitmap(g, HEART, 6, 7, Theme.CARD_RED);
        PixelArt.panel(g, 11, 8, 17, 21, 1, Theme.PAPER, Theme.INK);  // ace of spades in front
        bitmap(g, SPADE, 15, 14, Theme.INK);
        bitmap(g, ACE, 13, 10, Theme.INK);
        bitmap(g, ACE, 23, 22, Theme.INK);
        g.dispose();
        return image;
    }

    private static void bitmap(Graphics2D g, String[] rows, int x, int y, Color color) {
        g.setColor(color);
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) == '#') {
                    g.fillRect(x + c, y + r, 1, 1);
                }
            }
        }
    }
}
