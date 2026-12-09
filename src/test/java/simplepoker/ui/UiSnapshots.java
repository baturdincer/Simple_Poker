package simplepoker.ui;

import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import simplepoker.engine.Stage;

/**
 * Plays scripted hands and saves screenshots of the window content (needs a display, not
 * part of AllTests). Usage: {@code java ... simplepoker.ui.UiSnapshots <outputDir>}.
 */
public final class UiSnapshots {
    private UiSnapshots() {
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/snapshots");
        dir.mkdirs();
        SwingUtilities.invokeAndWait(() -> {
            try {
                showdownHand(dir);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        System.out.println("Snapshots written to " + dir.getAbsolutePath());
    }

    /** Finds a seed where calling down reaches a showdown, saving each stage. */
    private static void showdownHand(File dir) throws IOException {
        for (long seed = 1; seed < 200; seed++) {
            ManualScheduler s = new ManualScheduler();
            GameController c = GameControllerTest.controller(seed, s);
            PokerFrame frame = new PokerFrame(c);
            c.startHand();
            BufferedImage preflop = render(frame);
            c.setAmountToPotFraction(1.0);
            c.betOrRaise();
            BufferedImage thinking = render(frame);
            s.runAll();
            BufferedImage flop = null;
            while (c.table().stage().isBetting()) {
                if (c.table().stage() == Stage.FLOP && flop == null && c.isHumanTurn()) {
                    flop = render(frame);
                }
                if (c.isHumanTurn()) {
                    c.checkOrCall();
                } else {
                    s.runAll();
                }
            }
            if (flop != null && !c.table().outcome().byFold()) {
                save(preflop, dir, "1-preflop.png");
                save(thinking, dir, "2-ai-thinking.png");
                save(flop, dir, "3-flop.png");
                save(render(frame), dir, "4-showdown.png");
                frame.dispose();
                System.out.println("seed " + seed);
                return;
            }
            frame.dispose();
        }
        throw new IllegalStateException("no showdown seed found");
    }

    static BufferedImage render(PokerFrame frame) {
        Container content = frame.getContentPane();
        BufferedImage img = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        content.paint(g);
        g.dispose();
        return img;
    }

    static void save(BufferedImage img, File dir, String name) throws IOException {
        ImageIO.write(img, "png", new File(dir, name));
    }
}
