package simplepoker.ui;

import static simplepoker.Cards.cards;

import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import simplepoker.engine.HandOutcome;
import simplepoker.engine.Player;
import simplepoker.engine.Stage;
import simplepoker.model.Deck;

/**
 * Plays scripted hands on virtual time and saves screenshots of the window content,
 * including frames in the middle of animations (needs a display, not part of AllTests).
 * Usage: {@code java ... simplepoker.ui.UiSnapshots <outputDir>}.
 */
public final class UiSnapshots {
    /** Bots: Rocky Ad Ac, Blaze Kd Kc, Lucky Qs Qc; you 7c 2h; board As Ks Qd, 9h, 4c. */
    static final String TRIPS_DECK = "Ad Kd Qs 7c Ac Kc Qc 2h 3c As Ks Qd 3d 9h 3h 4c";
    /** You As Kc, Blaze Ad Qs: aces, decided by the king kicker. */
    static final String KICKER_DECK = "3h Ad 5c As 8d Qs 6c Kc Jd Ah 9s 7d Jc 4c Js 2h";

    private UiSnapshots() {
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "build/snapshots");
        dir.mkdirs();
        SwingUtilities.invokeAndWait(() -> {
            try {
                flow(dir);
                showdown(dir);
                kicker(dir);
                timeUp(dir);
                broke(dir);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        });
        System.out.println("Snapshots written to " + dir.getAbsolutePath());
    }

    /** Dealing, your turn, a bot thinking and the flop being turned up. */
    private static void flow(File dir) throws IOException {
        VirtualTime t = new VirtualTime();
        GameController c = GameControllerTest.controller(4, t);
        PokerFrame f = new PokerFrame(c);
        c.startHand();
        t.advance(560);
        save(f, dir, "01-dealing.png");
        t.runUntil(c::isHumanTurn);
        t.advance(2600);
        save(f, dir, "02-your-turn.png");
        c.checkOrCall();
        t.runUntil(() -> c.turnPlayer() != null || !c.table().stage().isBetting());
        t.advance(Math.min(1800, Math.max(0, t.nextDue() - t.now() - 50)));
        save(f, dir, "03-bot-thinking.png");
        while (c.table().stage() == Stage.PREFLOP) {
            if (c.isHumanTurn()) {
                c.checkOrCall();
            } else {
                t.runNext();
            }
        }
        if (c.table().stage() == Stage.FLOP) {
            t.advance(120 + 280 + 230);
            save(f, dir, "04-flop-flipping.png");
        }
        f.dispose();
    }

    private static void showdown(File dir) throws IOException {
        VirtualTime t = new VirtualTime();
        GameController c = GameControllerTest.controller(1, t);
        c.table().setDeckFactory(() -> Deck.stacked(cards(TRIPS_DECK)));
        PokerFrame f = new PokerFrame(c);
        c.startHand();
        GameControllerTest.playHand(c, t);
        if (!c.table().outcome().byFold()) {
            t.advance(300);
            save(f, dir, "05-showdown-reveal.png");
        }
        t.runUntil(c::isResultVisible);
        t.advance(1000);
        save(f, dir, "06-showdown-result.png");
        HandOutcome o = c.table().outcome();
        for (Player p : c.table().playersInHand()) {
            if (!o.topPlayers().contains(p)) {
                f.tablePanel().inspect(c.table().seatOf(p));
                save(f, dir, "07-inspect-other-hand.png");
                break;
            }
        }
        f.dispose();
    }

    private static void kicker(File dir) throws IOException {
        for (long seed = 1; seed < 60; seed++) {
            VirtualTime t = new VirtualTime();
            GameController c = GameControllerTest.controller(seed, t);
            c.table().setDeckFactory(() -> Deck.stacked(cards(KICKER_DECK)));
            PokerFrame f = new PokerFrame(c);
            c.startHand();
            GameControllerTest.playHand(c, t);
            HandOutcome o = c.table().outcome();
            if (!o.byFold() && !o.isSplit() && o.kickerOf(o.topPlayers().get(0)).isPresent()) {
                t.runUntil(c::isResultVisible);
                t.advance(1000);
                save(f, dir, "08-kicker.png");
                f.dispose();
                return;
            }
            f.dispose();
        }
        System.out.println("no kicker showdown found");
    }

    private static void timeUp(File dir) throws IOException {
        VirtualTime t = new VirtualTime();
        GameController c = GameControllerTest.controller(3, t);
        PokerFrame f = new PokerFrame(c);
        c.startHand();
        t.runUntil(c::isHumanTurn);
        t.advance(6200);
        save(f, dir, "09-time-running-out.png");
        t.advance(1000);
        save(f, dir, "10-times-up.png");
        f.dispose();
    }

    private static void broke(File dir) throws IOException {
        VirtualTime t = new VirtualTime();
        GameController c = GameControllerTest.controller(1, t, 10, 1000, 1000, 1000);
        c.table().setDeckFactory(() -> Deck.stacked(cards(TRIPS_DECK)));
        PokerFrame f = new PokerFrame(c);
        c.startHand();
        GameControllerTest.playHand(c, t);
        t.runUntil(c::isResultVisible);
        t.advance(1000);
        save(f, dir, "11-out-of-chips.png");
        TokenDialog d = new TokenDialog(f, "OUT OF CHIPS", "Add simulation tokens to keep playing.", new int[] {100, 500, 1000});
        Container content = d.getContentPane();
        BufferedImage img = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        content.paint(g);
        g.dispose();
        ImageIO.write(img, "png", new File(dir, "12-token-dialog.png"));
        d.dispose();
        f.dispose();
    }

    static void save(PokerFrame frame, File dir, String name) throws IOException {
        frame.controlBar().refresh();
        Container content = frame.getContentPane();
        BufferedImage img = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        content.paint(g);
        g.dispose();
        ImageIO.write(img, "png", new File(dir, name));
    }
}
