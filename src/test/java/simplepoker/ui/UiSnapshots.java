package simplepoker.ui;

import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import simplepoker.Cards;
import simplepoker.engine.Stage;
import simplepoker.model.Deck;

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
                stackedHand(dir, "Qc Kh Qd 5d 2s Ks 5c 9h", "6-two-pair.png");
                stackedHand(dir, "2h 2c 3s 3d 9c Ah Kd Qc", "7-split-pot.png");
                stackedHand(dir, "Jc 7s Jd 7h 2s 7d Ac 7c", "8-four-of-a-kind.png");
                brokeHand(dir);
                stackedHand(dir, "Qc Kc 3d 2d 9s Ah Ad 7s", "11-kicker.png");
                stackedHand(dir, "Kd Kc 8d 9h 2s Kh 5c 5s", "12-two-pair-kicker.png");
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
                int loser = c.table().outcome().isWinner(c.table().players().get(0)) ? 1 : 0;
                frame.tablePanel().inspect(loser);
                save(render(frame), dir, "5-inspect-other-hand.png");
                frame.dispose();
                System.out.println("seed " + seed);
                return;
            }
            frame.dispose();
        }
        throw new IllegalStateException("no showdown seed found");
    }

    /** Plays a hand from a stacked deck (seat 1, seat 0, seat 1, seat 0, burn, flop), calling down. */
    private static void stackedHand(File dir, String deck, String name) throws IOException {
        ManualScheduler s = new ManualScheduler();
        GameController c = GameControllerTest.controller(1, s);
        c.table().setDeckFactory(() -> Deck.stacked(Cards.cards(deck)));
        PokerFrame frame = new PokerFrame(c);
        c.startHand();
        while (c.table().stage().isBetting()) {
            if (c.isHumanTurn()) {
                c.checkOrCall();
            } else {
                s.runAll();
            }
        }
        save(render(frame), dir, name);
        frame.dispose();
    }

    /** The human loses the last chips: "add tokens" state plus the token dialog. */
    private static void brokeHand(File dir) throws IOException {
        ManualScheduler s = new ManualScheduler();
        GameController c = GameControllerTest.controller(1, s, 10, 1000);
        c.table().setDeckFactory(() -> Deck.stacked(Cards.cards("As 7c Ad 2d 3h Ah Kc 9s")));
        PokerFrame frame = new PokerFrame(c);
        c.startHand();
        save(render(frame), dir, "9-out-of-chips.png");
        TokenDialog d = new TokenDialog(frame, "OUT OF CHIPS", "Add simulation tokens to keep playing.", new int[] {100, 500, 1000});
        Container content = d.getContentPane();
        BufferedImage img = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        content.paint(g);
        g.dispose();
        save(img, dir, "10-token-dialog.png");
        d.dispose();
        frame.dispose();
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
