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
        return get(card.imageName());
    }

    /** Red card back, used for cards the player is not allowed to see. */
    public static BufferedImage backRed() {
        return get("backR");
    }

    /** Dark card back, used for undealt board cards. */
    public static BufferedImage backDark() {
        return get("backB");
    }

    private static synchronized BufferedImage get(String name) {
        return CACHE.computeIfAbsent(name, CardSprites::load);
    }

    private static BufferedImage load(String name) {
        String path = "/Cards/" + name + ".png";
        try (InputStream in = CardSprites.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing card sprite " + path);
            }
            BufferedImage src = ImageIO.read(in);
            BufferedImage scaled = new BufferedImage(src.getWidth() * SCALE, src.getHeight() * SCALE,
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
