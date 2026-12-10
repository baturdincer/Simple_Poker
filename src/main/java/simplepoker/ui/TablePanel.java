package simplepoker.ui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;
import javax.swing.JComponent;
import simplepoker.engine.HandOutcome;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Showdown;
import simplepoker.engine.Stage;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;

/**
 * Draws the table in the 1.0 style: green felt, yellow Ink Free headline and the
 * pixel-art cards, with name plates, chip stacks, the pot and a short action log.
 * Seat 0 (left) is the human player, seat 1 (right) the computer.
 *
 * <p>At showdown the cards of the winning combination are lifted and framed in gold while
 * every other card is dimmed; the hand name and its cards are shown under the headline.
 * Clicking a player's cards shows that player's combination instead (click again or on the
 * board to go back to the winner).
 */
public final class TablePanel extends JComponent {
    public static final int WIDTH = 1400;
    public static final int HEIGHT = 640;

    static final int CW = CardSprites.WIDTH;
    static final int CH = CardSprites.HEIGHT;
    static final int[] HOLE_X = {110, 1110};
    static final int HOLE_Y = 280;
    static final int FAN_DX = 48;
    static final int FAN_DY = 36;
    static final int BOARD_X = 484;
    static final int BOARD_Y = 296;
    static final int BOARD_GAP = 24;
    static final int PLATE_W = 260;
    static final int PLATE_H = 78;
    static final int PLATE_Y = 172;
    static final int[] BET_CX = {385, 1013};
    static final int TAG_Y = 552;
    static final int PX = 4;
    static final int LIFT = 18;
    static final int KICKER_LIFT = 8;
    static final int MINI_W = 40;
    static final int MINI_H = 52;

    private final GameController controller;
    /** Seat whose combination is inspected at showdown, or -1 for the winner. */
    private int inspectSeat = -1;
    private int inspectHand;

    public TablePanel(GameController controller) {
        this.controller = controller;
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                onClick(e.getX(), e.getY());
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                boolean over = isShowdown(controller.table()) && seatAt(e.getX(), e.getY()) >= 0;
                setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    // ---- selection ----

    /** Shows {@code seat}'s combination at showdown; -1 shows the winner's again. */
    public void inspect(int seat) {
        inspectSeat = seat;
        inspectHand = controller.table().handNumber();
        repaint();
    }

    int inspectedSeat() {
        return inspectHand == controller.table().handNumber() && isShowdown(controller.table()) ? inspectSeat : -1;
    }

    private void onClick(int x, int y) {
        if (!isShowdown(controller.table())) {
            return;
        }
        int seat = seatAt(x, y);
        inspect(seat >= 0 && seat != inspectedSeat() ? seat : -1);
    }

    private static int seatAt(int x, int y) {
        for (int seat = 0; seat < 2; seat++) {
            Rectangle r = new Rectangle(HOLE_X[seat] - 16, HOLE_Y - LIFT - 16, CW + FAN_DX + 32, TAG_Y - HOLE_Y + LIFT + 32);
            if (r.contains(x, y)) {
                return seat;
            }
        }
        return -1;
    }

    /** Cards to highlight right now (empty outside a showdown). */
    Set<Card> focusCards(PokerTable table) {
        if (!isShowdown(table)) {
            return Set.of();
        }
        HandOutcome o = table.outcome();
        int seat = inspectedSeat();
        return seat >= 0 ? Set.copyOf(o.handOf(table.players().get(seat)).combination()) : o.winningCards();
    }

    /** The player whose hand is shown in the ribbon: the inspected one, else the single winner. */
    private Player focusPlayer(PokerTable table) {
        if (!isShowdown(table)) {
            return null;
        }
        int seat = inspectedSeat();
        if (seat >= 0) {
            return table.players().get(seat);
        }
        HandOutcome o = table.outcome();
        return o.isSplit() ? null : o.winners().get(0);
    }

    /** The kicker that decided the shown hand, if a kicker decided it. */
    Card kickerCard(PokerTable table) {
        Player p = focusPlayer(table);
        return p == null ? null : table.outcome().kickerOf(p).orElse(null);
    }

    // ---- painting ----

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        PokerTable table = controller.table();

        g.setColor(Theme.FELT);
        g.fillRect(0, 0, getWidth(), getHeight());
        PixelArt.notchedFrame(g, 16, 16, getWidth() - 32, getHeight() - 32, PX, Theme.FELT_DARK);

        Set<Card> focus = focusCards(table);
        Card kicker = kickerCard(table);
        drawHeadline(g, table);
        List<Player> players = table.players();
        for (int seat = 0; seat < 2; seat++) {
            Player p = players.get(seat);
            drawNameplate(g, table, p, seat);
            drawHoleCards(g, table, p, seat, focus, kicker);
            drawBet(g, table, p, seat);
            drawTag(g, table, p, seat);
        }
        drawBoard(g, table, focus, kicker);
        drawPot(g, table);
        drawLog(g, table);
        drawHint(g, table);
    }

    private void drawHint(Graphics2D g, PokerTable table) {
        if (table.stage() != Stage.HAND_OVER) {
            return;
        }
        String hint;
        Color color = new Color(255, 255, 255, 170);
        if (controller.humanNeedsTokens()) {
            hint = "Out of chips!  Add tokens to keep playing";
            color = Theme.GOLD;
        } else if (isShowdown(table)) {
            hint = (inspectedSeat() >= 0 ? "Click again to show the winning hand" : "Click a player's cards to inspect that hand")
                    + "   -   NEW HAND to play again";
        } else {
            hint = "Press NEW HAND to play again";
        }
        PixelArt.centeredShadowText(g, hint, WIDTH / 2, 614, Theme.font(18), color, Theme.SHADOW, 1);
    }

    // ---- headline ----

    private void drawHeadline(Graphics2D g, PokerTable table) {
        HandOutcome o = table.outcome();
        String title;
        String sub = "";
        if (table.stage() == Stage.WAITING) {
            title = "Simple Poker";
        } else if (table.stage() == Stage.HAND_OVER && o != null) {
            title = resultTitle(o);
            if (o.byFold()) {
                sub = o.folder().name() + " folded";
            }
        } else if (controller.isHumanTurn()) {
            title = "Your move";
            LegalActions l = table.legalActions();
            sub = streetName(table) + "  -  " + (l.canCall() ? "To call: " + l.callAmount() : "Check or bet");
            if (table.board().size() == 3) {
                sub += "  -  You have " + Showdown.handOf(controller.human().holeCards(), table.board()).name();
            }
        } else {
            Player p = table.toAct();
            title = (p == null ? "Dealer" : p.name()) + " is thinking...";
            sub = streetName(table);
        }
        PixelArt.centeredShadowText(g, title, WIDTH / 2, 84, Theme.font(50), Theme.GOLD, Theme.SHADOW, 3);
        if (isShowdown(table)) {
            drawCombinationRibbon(g, table);
        } else if (!sub.isEmpty()) {
            PixelArt.centeredShadowText(g, sub, WIDTH / 2, 128, Theme.font(26), Theme.PAPER, Theme.SHADOW, 2);
        }
    }

    private static String streetName(PokerTable table) {
        return table.stage() == Stage.PREFLOP ? "Pre-flop" : "Flop";
    }

    static String resultTitle(HandOutcome o) {
        if (o.isSplit()) {
            return "Split pot - " + (o.pot() / 2) + " each";
        }
        return o.winners().get(0).name() + " wins " + o.pot();
    }

    /**
     * "Full House, Kings over Fives" followed by small pixel cards of the combination and,
     * when a kicker decided the hand, "kicker" and that card.
     */
    private void drawCombinationRibbon(Graphics2D g, PokerTable table) {
        HandOutcome o = table.outcome();
        int seat = inspectedSeat();
        HandResult hand = seat >= 0 ? o.handOf(table.players().get(seat)) : o.winningHand();
        String label = (seat >= 0 ? table.players().get(seat).name() + ": " : "") + hand.name();
        List<Card> combo = hand.combination();
        Card kicker = kickerCard(table);

        Font font = Theme.font(30);
        Font small = Theme.font(22);
        String kickerLabel = "kicker";
        int labelW = PixelArt.textWidth(g, label, font);
        int cardsW = combo.size() * (MINI_W + 8) - 8;
        int kickerW = kicker == null ? 0 : 24 + PixelArt.textWidth(g, kickerLabel, small) + 10 + MINI_W;
        int total = labelW + 20 + cardsW + kickerW;
        int x = WIDTH / 2 - total / 2;
        int y = 98;
        PixelArt.panel(g, x - 18, y - 6, total + 36, MINI_H + 12, PX, Theme.FELT_DARK, Theme.INK);
        PixelArt.shadowText(g, label, x, y + 36, font, Theme.GOLD, Theme.SHADOW, 2);
        int cx = x + labelW + 20;
        for (Card c : combo) {
            drawMiniCard(g, c, cx, y);
            cx += MINI_W + 8;
        }
        if (kicker != null) {
            cx += 16;
            PixelArt.shadowText(g, kickerLabel, cx, y + 34, small, Theme.PAPER, Theme.SHADOW, 2);
            cx += PixelArt.textWidth(g, kickerLabel, small) + 10;
            drawMiniCard(g, kicker, cx, y);
        }
    }

    private static void drawMiniCard(Graphics2D g, Card card, int x, int y) {
        PixelArt.panel(g, x, y, MINI_W, MINI_H, 3, Theme.PAPER, Theme.INK);
        Color ink = card.suit().isRed() ? Theme.CARD_RED : Theme.INK;
        g.setColor(ink);
        Font rank = Theme.font(card.rank() == 10 ? 18 : 22);
        int rw = PixelArt.textWidth(g, card.rankLabel(), rank);
        PixelArt.drawText(g, card.rankLabel(), x + (MINI_W - rw) / 2, y + 22, rank);
        Font suit = Theme.font(24);
        String s = String.valueOf(card.suit().symbol());
        int sw = PixelArt.textWidth(g, s, suit);
        PixelArt.drawText(g, s, x + (MINI_W - sw) / 2, y + 46, suit);
    }

    // ---- players ----

    private void drawNameplate(Graphics2D g, PokerTable table, Player p, int seat) {
        int cx = groupCenter(seat);
        int x = cx - PLATE_W / 2;
        HandOutcome o = table.outcome();
        boolean won = table.stage() == Stage.HAND_OVER && o != null && o.isWinner(p);
        boolean active = table.toAct() == p || won;
        PixelArt.panel(g, x, PLATE_Y, PLATE_W, PLATE_H, PX, Theme.FELT_DARK, active ? Theme.GOLD : Theme.INK);

        String name = p.name() + (p.isHuman() ? " (you)" : "");
        g.setColor(active ? Theme.GOLD : Theme.PAPER);
        PixelArt.drawText(g, name, x + 18, PLATE_Y + 34, Theme.font(26));

        PixelArt.chip(g, x + 18, PLATE_Y + 44, 3, Theme.CARD_RED);
        g.setColor(Theme.PAPER);
        PixelArt.drawText(g, String.valueOf(p.chips()), x + 50, PLATE_Y + 66, Theme.font(24));

        String right = null;
        if (won) {
            right = "+" + o.payouts().get(p);
        } else if (p.pendingTokens() > 0) {
            right = "+" + p.pendingTokens() + " next hand";
        }
        if (right != null) {
            Font f = Theme.font(won ? 24 : 18);
            g.setColor(Theme.GOLD);
            PixelArt.drawText(g, right, x + PLATE_W - 16 - PixelArt.textWidth(g, right, f), PLATE_Y + 66, f);
        }

        if (table.buttonPlayer() == p) {
            int bx = x + PLATE_W - 22;
            int by = PLATE_Y - 16;
            PixelArt.disc(g, bx, by, 8, 4, Theme.INK);
            PixelArt.disc(g, bx + 4, by + 4, 6, 4, Theme.PAPER);
            Font f = Theme.font(18);
            g.setColor(Theme.INK);
            PixelArt.drawText(g, "D", bx + 16 - PixelArt.textWidth(g, "D", f) / 2, by + 22, f);
        }
    }

    private void drawHoleCards(Graphics2D g, PokerTable table, Player p, int seat, Set<Card> focus, Card kicker) {
        List<Card> hole = p.holeCards();
        boolean reveal = p.isHuman() || isShowdown(table);
        // two passes so a highlighted card is never covered by the card fanned over it
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < hole.size(); i++) {
                Card card = hole.get(i);
                CardState state = cardState(card, focus, kicker, p.hasFolded());
                if (state.raised() != (pass == 1)) {
                    continue;
                }
                BufferedImage img = reveal ? CardSprites.face(card) : CardSprites.backRed();
                drawCard(g, img, HOLE_X[seat] + i * FAN_DX, HOLE_Y + i * FAN_DY, state);
            }
        }
    }

    private void drawBet(Graphics2D g, PokerTable table, Player p, int seat) {
        if (!table.stage().isBetting() || p.streetBet() == 0) {
            return;
        }
        int cx = BET_CX[seat];
        PixelArt.chipStack(g, cx - 12, 462, 3, p.streetBet());
        PixelArt.centeredShadowText(g, String.valueOf(p.streetBet()), cx, 496, Theme.font(24), Theme.PAPER, Theme.SHADOW, 2);
    }

    private void drawTag(Graphics2D g, PokerTable table, Player p, int seat) {
        String tag;
        String kickerLine = null;
        Color color = Theme.GOLD;
        if (isShowdown(table)) {
            HandOutcome o = table.outcome();
            tag = o.handOf(p).name();
            kickerLine = o.kickerOf(p).map(k -> HandResult.word(k.rank()) + " kicker").orElse(null);
            boolean emphasised = inspectedSeat() >= 0 ? inspectedSeat() == seat : o.isWinner(p);
            color = emphasised ? Theme.GOLD : new Color(255, 255, 255, 170);
        } else {
            tag = p.lastAction();
        }
        if (tag != null && !tag.isEmpty()) {
            Font font = fitFont(g, tag, 28, 300);
            PixelArt.centeredShadowText(g, tag, groupCenter(seat), TAG_Y, font, color, Theme.SHADOW, 2);
        }
        if (kickerLine != null) {
            PixelArt.centeredShadowText(g, kickerLine, groupCenter(seat), TAG_Y + 28, Theme.font(20), color, Theme.SHADOW, 2);
        }
    }

    /** Largest font from {@code size} down to 18 that fits {@code text} into {@code maxWidth}. */
    private static Font fitFont(Graphics2D g, String text, int size, int maxWidth) {
        Font font = Theme.font(size);
        while (size > 18 && PixelArt.textWidth(g, text, font) > maxWidth) {
            font = Theme.font(--size);
        }
        return font;
    }

    // ---- board, pot, log ----

    private void drawBoard(Graphics2D g, PokerTable table, Set<Card> focus, Card kicker) {
        List<Card> board = table.board();
        for (int i = 0; i < 3; i++) {
            int x = BOARD_X + i * (CW + BOARD_GAP);
            if (i < board.size()) {
                drawCard(g, CardSprites.face(board.get(i)), x, BOARD_Y, cardState(board.get(i), focus, kicker, false));
            } else if (table.stage() != Stage.WAITING) {
                PixelArt.notchedFrame(g, x, BOARD_Y, CW, CH, PX, Theme.FELT_DARK);
            }
        }
    }

    private void drawPot(Graphics2D g, PokerTable table) {
        int pot = table.collectedPot();
        if (!table.stage().isBetting() || pot == 0) {
            return;
        }
        String text = "POT " + pot;
        Font font = Theme.font(30);
        int total = 34 + PixelArt.textWidth(g, text, font);
        int x = WIDTH / 2 - total / 2;
        PixelArt.chip(g, x, 246, 3, Theme.CARD_RED);
        PixelArt.shadowText(g, text, x + 34, 268, font, Theme.GOLD, Theme.SHADOW, 2);
    }

    private void drawLog(Graphics2D g, PokerTable table) {
        List<String> log = table.log();
        int lines = Math.min(3, log.size());
        for (int i = 0; i < lines; i++) {
            String line = log.get(log.size() - lines + i);
            Color c = i == lines - 1 ? Theme.PAPER : new Color(255, 255, 255, 150);
            PixelArt.centeredShadowText(g, line, WIDTH / 2, 528 + i * 28, Theme.font(20), c, Theme.SHADOW, 2);
        }
    }

    // ---- cards ----

    /** NORMAL during play; at showdown HIGHLIGHT (combination), KICKER (deciding kicker) or DIM. */
    enum CardState {
        NORMAL, HIGHLIGHT, KICKER, DIM;

        boolean raised() {
            return this == HIGHLIGHT || this == KICKER;
        }
    }

    private static CardState cardState(Card card, Set<Card> focus, Card kicker, boolean folded) {
        if (folded) {
            return CardState.DIM;
        }
        if (focus.isEmpty()) {
            return CardState.NORMAL;
        }
        if (focus.contains(card)) {
            return CardState.HIGHLIGHT;
        }
        return card.equals(kicker) ? CardState.KICKER : CardState.DIM;
    }

    static boolean isShowdown(PokerTable table) {
        return table.stage() == Stage.HAND_OVER && table.outcome() != null && !table.outcome().byFold();
    }

    static int groupCenter(int seat) {
        return HOLE_X[seat] + (CW + FAN_DX) / 2;
    }

    static void drawCard(Graphics2D g, BufferedImage img, int x, int y, CardState state) {
        if (state == CardState.HIGHLIGHT) {
            y -= LIFT;
            g.setColor(Theme.SHADOW);
            g.fillRect(x + 8, y + LIFT + 6, CW, CH - LIFT);
            PixelArt.notchedRect(g, x - 10, y - 10, CW + 20, CH + 20, PX, Theme.INK);
            PixelArt.notchedRect(g, x - 6, y - 6, CW + 12, CH + 12, PX, Theme.GOLD);
            sparkle(g, x - 22, y - 22);
            sparkle(g, x + CW + 10, y + CH + 10);
        } else if (state == CardState.KICKER) {
            // smaller lift and a white frame: part of the result, but not the combination
            y -= KICKER_LIFT;
            g.setColor(Theme.SHADOW);
            g.fillRect(x + 6, y + KICKER_LIFT + 6, CW, CH - KICKER_LIFT);
            PixelArt.notchedRect(g, x - 8, y - 8, CW + 16, CH + 16, PX, Theme.INK);
            PixelArt.notchedRect(g, x - 4, y - 4, CW + 8, CH + 8, PX, Theme.PAPER);
        } else {
            g.setColor(Theme.SHADOW);
            g.fillRect(x + 6, y + 6, CW, CH);
        }
        g.drawImage(img, x, y, null);
        if (state == CardState.DIM) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            g.setColor(Theme.INK);
            g.fillRect(x, y, CW, CH);
            g.setComposite(old);
        }
    }

    /** A 3×3-block pixel "twinkle" (plus sign). */
    private static void sparkle(Graphics2D g, int x, int y) {
        g.setColor(Theme.GOLD);
        g.fillRect(x + 4, y, 4, 12);
        g.fillRect(x, y + 4, 12, 4);
    }
}
