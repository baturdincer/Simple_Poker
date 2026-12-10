package simplepoker.ui;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import simplepoker.model.Card;

/**
 * Loads the 64×89 pixel-art card sprites once and keeps copies scaled by an integer
 * factor with nearest-neighbour sampling, so every sprite pixel stays a crisp square.
 *
 * <p>1.0 read the PNG again for every {@code Card} created (52 reads per hand) and drew it
 * at a non-integer scale; this cache does a single read per sprite.
 */
public final class CardSprites {
    public static final int SOURCE_WIDTH = 64;
    public static final int SOURCE_HEIGHT = 89;
    public static final int SCALE = 2;
    public static final int WIDTH = SOURCE_WIDTH * SCALE;
    public static final int HEIGHT = SOURCE_HEIGHT * SCALE;

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private CardSprites() {
    }

    public static BufferedImage face(Card card) {
        return face(card, SCALE);
    }

    /** Red card back, used for cards the player is not allowed to see. */
    public static BufferedImage backRed() {
        return backRed(SCALE);
    }

    /** Dark card back, used for board cards that are not turned up yet. */
    public static BufferedImage backDark() {
        return backDark(SCALE);
    }

    /** Face at an integer scale (1 = the original 64×89 sprite). */
    public static BufferedImage face(Card card, int scale) {
        return get(card.imageName(), scale);
    }

    public static BufferedImage backRed(int scale) {
        return get("backR", scale);
    }

    public static BufferedImage backDark(int scale) {
        return get("backB", scale);
    }

    private static synchronized BufferedImage get(String name, int scale) {
        return CACHE.computeIfAbsent(name + "@" + scale, key -> load(name, scale));
    }

    private static BufferedImage load(String name, int scale) {
        String path = "/Cards/" + name + ".png";
        try (InputStream in = CardSprites.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing card sprite " + path);
            }
            BufferedImage src = ImageIO.read(in);
            BufferedImage scaled = new BufferedImage(src.getWidth() * scale, src.getHeight() * scale,
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = scaled.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(src, 0, 0, scaled.getWidth(), scaled.getHeight(), null);
            g.dispose();
            return scaled;
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        }
    }
}
