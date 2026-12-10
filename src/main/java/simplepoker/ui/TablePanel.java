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
import java.util.stream.Collectors;
import javax.swing.JComponent;
import simplepoker.ai.BotAi;
import simplepoker.engine.HandOutcome;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Showdown;
import simplepoker.engine.Stage;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;

/**
 * Draws a four-seat Texas Hold'em table in the 1.0 style: green felt, yellow Ink Free
 * headline and the pixel-art cards. You sit at the bottom, the three computer players to
 * the left, top and right.
 *
 * <p>Animations run on a stepped, low frame rate grid so they look like sprite animation:
 * hole cards fly in from the middle of the table, board and showdown cards flip over (the
 * sprite narrows to a sliver and widens again with the other side up) and sparkle when they
 * land. A pixel timer bar at the top drains while the player to act thinks.
 *
 * <p>At showdown the cards of the best hand are lifted and framed in gold, the kicker that
 * decided it (if any) gets a white frame, and every other card is dimmed. Clicking a
 * player's cards shows that player's hand instead.
 */
public final class TablePanel extends JComponent {
    public static final int WIDTH = 1400;
    public static final int HEIGHT = 640;

    static final int PX = 4;
    static final int PLATE_W = 250;
    static final int PLATE_H = 74;
    static final int BOARD_X = 348;
    static final int BOARD_Y = 250;
    static final int BOARD_STEP = CardSprites.WIDTH + 16;
    static final int MINI_W = 40;
    static final int MINI_H = 52;
    static final int BAR_X = 450;
    static final int BAR_Y = 10;
    static final int BAR_W = 500;
    static final int BAR_H = 36;
    static final int BAR_SEGMENTS = 28;
    static final int DECK_X = 700;
    static final int DECK_Y = 339;
    /** Animations advance in steps of this many milliseconds (about 12 frames per second). */
    static final int FRAME_MS = 80;

    /**
     * Where a seat is drawn.
     *
     * @param tagAlign 0 = tag centred on tagX, 1 = right-aligned to tagX
     */
    record Seat(int plateX, int plateY, int cardX, int cardY, int scale, int fanDx,
                int tagX, int tagY, int tagAlign, int betX, int betY, boolean discBelow) {

        int cardW() {
            return CardSprites.SOURCE_WIDTH * scale;
        }

        int cardH() {
            return CardSprites.SOURCE_HEIGHT * scale;
        }

        Rectangle cardArea() {
            int m = 12 * scale;
            return new Rectangle(cardX - m, cardY - m, cardW() + fanDx + 2 * m, cardH() + 2 * m);
        }
    }

    static final Seat[] SEATS = {
        new Seat(820, 470, 600, 454, 2, 72, 945, 570, 0, 520, 484, false), // you, bottom
        new Seat(30, 250, 80, 342, 1, 36, 155, 456, 0, 290, 472, false),   // left
        new Seat(575, 48, 840, 44, 1, 36, 560, 85, 1, 960, 118, true),     // top
        new Seat(1120, 250, 1170, 342, 1, 36, 1245, 456, 0, 1080, 472, false), // right
    };

    private final GameController controller;
    /** Seat whose hand is inspected at showdown, or -1 for the best hand. */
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
                boolean over = showResult() && seatAt(e.getX(), e.getY()) >= 0;
                setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    // ---- selection ----

    /** Shows {@code seat}'s hand at showdown; -1 shows the best hand again. */
    public void inspect(int seat) {
        inspectSeat = seat;
        inspectHand = controller.table().handNumber();
        repaint();
    }

    int inspectedSeat() {
        if (inspectHand != controller.table().handNumber() || !showResult() || inspectSeat < 0) {
            return -1;
        }
        Player p = controller.table().players().get(inspectSeat);
        return controller.table().outcome().handOf(p) == null ? -1 : inspectSeat;
    }

    private void onClick(int x, int y) {
        if (!showResult()) {
            return;
        }
        int seat = seatAt(x, y);
        inspect(seat >= 0 && seat != inspectedSeat() ? seat : -1);
    }

    private int seatAt(int x, int y) {
        List<Player> players = controller.table().players();
        for (int seat = 0; seat < players.size(); seat++) {
            if (SEATS[seat].cardArea().contains(x, y) && controller.table().outcome().handOf(players.get(seat)) != null) {
                return seat;
            }
        }
        return -1;
    }

    /** True when a showdown result is on screen (cards turned up, winner known). */
    private boolean showResult() {
        PokerTable t = controller.table();
        return controller.isResultVisible() && t.outcome() != null && !t.outcome().byFold();
    }

    /** Cards to highlight right now (empty unless a showdown result is shown). */
    Set<Card> focusCards() {
        if (!showResult()) {
            return Set.of();
        }
        HandOutcome o = controller.table().outcome();
        int seat = inspectedSeat();
        return seat >= 0 ? Set.copyOf(o.handOf(controller.table().players().get(seat)).combination()) : o.winningCards();
    }

    /** The kicker that decided the shown hand, if a kicker decided it. */
    Card kickerCard() {
        if (!showResult()) {
            return null;
        }
        HandOutcome o = controller.table().outcome();
        int seat = inspectedSeat();
        Player p;
        if (seat >= 0) {
            p = controller.table().players().get(seat);
        } else if (o.isSplit()) {
            return null;
        } else {
            p = o.topPlayers().get(0);
        }
        return o.kickerOf(p).orElse(null);
    }

    // ---- painting ----

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        PokerTable table = controller.table();

        g.setColor(Theme.FELT);
        g.fillRect(0, 0, getWidth(), getHeight());
        PixelArt.notchedFrame(g, 6, 6, getWidth() - 12, getHeight() - 12, PX, Theme.FELT_DARK);

        Set<Card> focus = focusCards();
        Card kicker = kickerCard();
        drawTimerBar(g);
        drawHeadline(g, table);
        drawBoard(g, table, focus, kicker);
        drawPot(g, table);
        List<Player> players = table.players();
        for (int seat = 0; seat < players.size(); seat++) {
            Player p = players.get(seat);
            drawNameplate(g, table, p, SEATS[seat]);
            drawBet(g, table, p, SEATS[seat]);
            drawTag(g, table, p, seat);
        }
        for (int seat = 0; seat < players.size(); seat++) {
            drawHoleCards(g, players.get(seat), SEATS[seat], focus, kicker);
        }
        drawLog(g);
        drawHint(g, table);
        drawFlash(g);
    }

    // ---- timer bar ----

    private void drawTimerBar(Graphics2D g) {
        Player p = controller.turnPlayer();
        double fraction = controller.turnFraction();
        long remaining = controller.turnRemainingMs();
        boolean blink = p != null && remaining < 2000 && (controller.now() / 160) % 2 == 0;

        PixelArt.panel(g, BAR_X, BAR_Y, BAR_W, BAR_H, PX, Theme.FELT_DEEP, blink ? Theme.CARD_RED : Theme.INK);
        int inner = BAR_W - 4 * PX;
        int seg = inner / BAR_SEGMENTS;
        int filled = p == null ? 0 : (int) Math.ceil(fraction * BAR_SEGMENTS);
        Color color = fraction > 0.5 ? Theme.GOLD : fraction > 0.25 ? new Color(0xFF9F1C) : Theme.CARD_RED;
        for (int i = 0; i < BAR_SEGMENTS; i++) {
            int x = BAR_X + 2 * PX + i * seg;
            int y = BAR_Y + 2 * PX;
            int h = BAR_H - 4 * PX;
            if (i < filled) {
                g.setColor(blink ? Theme.PAPER : color);
                g.fillRect(x, y, seg - 2, h);
                g.setColor(new Color(255, 255, 255, 120));
                g.fillRect(x, y, seg - 2, 3); // shine
            } else {
                g.setColor(Theme.FELT_DARK);
                g.fillRect(x, y + h - 4, seg - 2, 4);
            }
        }
        hourglass(g, BAR_X - 30, BAR_Y + 4, p != null ? Theme.GOLD : Theme.FELT_DARK, (controller.now() / 500) % 2 == 0);
        if (p != null) {
            String who = p == controller.human() ? "YOUR TURN" : p.name().toUpperCase();
            Font f = Theme.font(22);
            PixelArt.shadowText(g, who, BAR_X - 40 - PixelArt.textWidth(g, who, f), BAR_Y + 27, f, Theme.GOLD, Theme.SHADOW, 2);
            String secs = String.valueOf((remaining + 999) / 1000);
            PixelArt.shadowText(g, secs, BAR_X + BAR_W + 14, BAR_Y + 28, Theme.font(28), blink ? Theme.CARD_RED : Theme.PAPER,
                    Theme.SHADOW, 2);
        }
    }

    /** A 6×8-block hourglass; the sand flips between top and bottom. */
    private static void hourglass(Graphics2D g, int x, int y, Color sand, boolean sandTop) {
        int p = 3;
        String[] rows = {
            "######",
            ".#..#.",
            ".#..#.",
            "..##..",
            "..##..",
            ".#..#.",
            ".#..#.",
            "######",
        };
        g.setColor(Theme.INK);
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < 6; c++) {
                if (rows[r].charAt(c) == '#') {
                    g.fillRect(x + c * p, y + r * p, p, p);
                }
            }
        }
        g.setColor(sand);
        int sandRow = sandTop ? 1 : 5;
        g.fillRect(x + 2 * p, y + sandRow * p, 2 * p, 2 * p);
    }

    // ---- headline ----

    private void drawHeadline(Graphics2D g, PokerTable table) {
        HandOutcome o = table.outcome();
        String title;
        String sub = "";
        Player turn = controller.turnPlayer();
        if (table.stage() == Stage.WAITING) {
            title = "Simple Poker";
            sub = "Texas Hold'em";
        } else if (table.stage() == Stage.HAND_OVER) {
            if (controller.isResultVisible()) {
                title = resultTitle(o);
                if (o.byFold()) {
                    sub = "Everyone else folded";
                }
            } else {
                title = "Showdown!";
            }
        } else if (turn == null) {
            title = table.board().isEmpty() && !table.isAwaitingDeal() ? "Dealing..." : table.stage().displayName();
        } else if (controller.isHumanTurn()) {
            title = "Your move";
            LegalActions l = table.legalActions();
            sub = table.stage().displayName() + "  -  " + (l.canCall() ? "To call: " + l.callAmount() : "Check or bet");
            if (table.board().size() >= 3) {
                sub += "  -  You have " + Showdown.handOf(controller.human().holeCards(), table.board()).name();
            }
        } else {
            title = turn.name() + " is thinking" + ".".repeat((int) (controller.now() / 350 % 4));
            sub = table.stage().displayName();
        }
        PixelArt.centeredShadowText(g, title, WIDTH / 2, 170, fitFont(g, title, 40, 640), Theme.GOLD, Theme.SHADOW, 3);
        if (showResult()) {
            drawCombinationRibbon(g, table);
        } else if (!sub.isEmpty()) {
            PixelArt.centeredShadowText(g, sub, WIDTH / 2, 206, fitFont(g, sub, 22, 760), Theme.PAPER, Theme.SHADOW, 2);
        }
    }

    static String resultTitle(HandOutcome o) {
        if (o.isSplit() && o.topPlayers().size() == o.winners().size()) {
            return "Split pot: " + o.topPlayers().stream().map(TablePanel::shortName).collect(Collectors.joining(" & "));
        }
        return o.winners().stream().limit(2).map(w -> winText(w, o.payout(w))).collect(Collectors.joining(",  "));
    }

    private static String winText(Player p, int amount) {
        return (p.isHuman() ? "You win " : p.name() + " wins ") + amount;
    }

    private static String shortName(Player p) {
        return p.isHuman() ? "You" : p.name();
    }

    /** "Full House, Kings over Fives" followed by small pixel cards of the combination (and the kicker). */
    private void drawCombinationRibbon(Graphics2D g, PokerTable table) {
        HandOutcome o = table.outcome();
        int seat = inspectedSeat();
        Player p = seat >= 0 ? table.players().get(seat) : o.topPlayers().get(0);
        HandResult hand = o.handOf(p);
        String label = (seat >= 0 ? shortName(p) + ": " : "") + hand.name();
        List<Card> combo = hand.combination();
        Card kicker = kickerCard();

        Font font = Theme.font(28);
        Font small = Theme.font(20);
        String kickerLabel = "kicker";
        int labelW = PixelArt.textWidth(g, label, font);
        int cardsW = combo.size() * (MINI_W + 8) - 8;
        int kickerW = kicker == null ? 0 : 24 + PixelArt.textWidth(g, kickerLabel, small) + 10 + MINI_W;
        int total = labelW + 20 + cardsW + kickerW;
        int x = WIDTH / 2 - total / 2;
        int y = 180;
        PixelArt.panel(g, x - 18, y - 6, total + 36, MINI_H + 12, PX, Theme.FELT_DARK, Theme.INK);
        PixelArt.shadowText(g, label, x, y + 35, font, Theme.GOLD, Theme.SHADOW, 2);
        int cx = x + labelW + 20;
        for (Card c : combo) {
            drawMiniCard(g, c, cx, y);
            cx += MINI_W + 8;
        }
        if (kicker != null) {
            cx += 16;
            PixelArt.shadowText(g, kickerLabel, cx, y + 33, small, Theme.PAPER, Theme.SHADOW, 2);
            cx += PixelArt.textWidth(g, kickerLabel, small) + 10;
            drawMiniCard(g, kicker, cx, y);
        }
    }

    private static void drawMiniCard(Graphics2D g, Card card, int x, int y) {
        PixelArt.panel(g, x, y, MINI_W, MINI_H, 3, Theme.PAPER, Theme.INK);
        g.setColor(card.suit().isRed() ? Theme.CARD_RED : Theme.INK);
        Font rank = Theme.font(card.rank() == 10 ? 18 : 22);
        int rw = PixelArt.textWidth(g, card.rankLabel(), rank);
        PixelArt.drawText(g, card.rankLabel(), x + (MINI_W - rw) / 2, y + 22, rank);
        Font suit = Theme.font(24);
        String s = String.valueOf(card.suit().symbol());
        int sw = PixelArt.textWidth(g, s, suit);
        PixelArt.drawText(g, s, x + (MINI_W - sw) / 2, y + 46, suit);
    }

    // ---- seats ----

    private void drawNameplate(Graphics2D g, PokerTable table, Player p, Seat s) {
        int x = s.plateX();
        int y = s.plateY();
        HandOutcome o = table.outcome();
        boolean won = controller.isResultVisible() && o != null && o.isWinner(p);
        boolean active = controller.turnPlayer() == p || won;
        PixelArt.panel(g, x, y, PLATE_W, PLATE_H, PX, Theme.FELT_DARK, active ? Theme.GOLD : Theme.INK);

        String name = p.isHuman() ? p.name() + " (you)" : p.name();
        g.setColor(active ? Theme.GOLD : Theme.PAPER);
        PixelArt.drawText(g, name, x + 16, y + 31, Theme.font(24));
        if (controller.strategyOf(p) instanceof BotAi bot) {
            Font f = Theme.font(16);
            String style = bot.personality().style().toUpperCase();
            g.setColor(new Color(255, 255, 255, 150));
            PixelArt.drawText(g, style, x + PLATE_W - 14 - PixelArt.textWidth(g, style, f), y + 28, f);
        }

        PixelArt.chip(g, x + 16, y + 41, 3, Theme.CARD_RED);
        g.setColor(Theme.PAPER);
        PixelArt.drawText(g, String.valueOf(controller.displayChips(p)), x + 48, y + 63, Theme.font(22));

        String right = null;
        if (won) {
            right = "+" + o.payout(p);
        } else if (p.pendingTokens() > 0) {
            right = "+" + p.pendingTokens() + " next";
        }
        if (right != null) {
            Font f = Theme.font(won ? 22 : 16);
            g.setColor(Theme.GOLD);
            PixelArt.drawText(g, right, x + PLATE_W - 14 - PixelArt.textWidth(g, right, f), y + 63, f);
        }

        if (table.buttonPlayer() == p) {
            int bx = x + PLATE_W - 22;
            int by = s.discBelow() ? y + PLATE_H - 16 : y - 16;
            PixelArt.disc(g, bx, by, 8, 4, Theme.INK);
            PixelArt.disc(g, bx + 4, by + 4, 6, 4, Theme.PAPER);
            Font f = Theme.font(18);
            g.setColor(Theme.INK);
            PixelArt.drawText(g, "D", bx + 16 - PixelArt.textWidth(g, "D", f) / 2, by + 22, f);
        }
        if (p.hasFolded() || (table.stage().isBetting() && p.holeCards().isEmpty())) {
            dim(g, x, y, PLATE_W, PLATE_H, 0.4f);
        }
    }

    private void drawHoleCards(Graphics2D g, Player p, Seat s, Set<Card> focus, Card kicker) {
        if (p.hasFolded()) {
            return; // mucked
        }
        List<Card> hole = p.holeCards();
        // two passes so a lifted card is never covered by the card fanned over it
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < hole.size(); i++) {
                Card card = hole.get(i);
                CardState state = cardState(card, focus, kicker);
                if (state.raised() != (pass == 1)) {
                    continue;
                }
                int tx = s.cardX() + i * s.fanDx();
                int ty = s.cardY();
                double deal = controller.dealProgress(card);
                if (deal < 0) {
                    continue;
                }
                if (deal < 1) {
                    drawFlying(g, s, tx, ty, deal);
                    continue;
                }
                double flip = controller.flipProgress(card);
                boolean faceUp = !Double.isNaN(flip) && flip >= 0.5;
                drawCard(g, card, faceUp, false, tx, ty, s.scale(), state, flip);
            }
        }
    }

    /** A card back on its way from the middle of the table to a seat, moving in pixel steps. */
    private static void drawFlying(Graphics2D g, Seat s, int tx, int ty, double progress) {
        double p = Math.floor(progress * 6) / 6.0;
        int w = s.cardW();
        int h = s.cardH();
        int sx = DECK_X - w / 2;
        int sy = DECK_Y - h / 2;
        int x = snap(sx + (tx - sx) * p);
        int y = snap(sy + (ty - sy) * p) - (int) (Math.sin(Math.PI * p) * 24) / 4 * 4;
        g.setColor(Theme.SHADOW);
        g.fillRect(x + 4, y + 4, w, h);
        g.drawImage(CardSprites.backRed(s.scale()), x, y, null);
    }

    private static int snap(double v) {
        return (int) Math.round(v / 4) * 4;
    }

    private void drawBet(Graphics2D g, PokerTable table, Player p, Seat s) {
        if (!table.stage().isBetting() || p.streetBet() == 0) {
            return;
        }
        PixelArt.chipStack(g, s.betX(), s.betY(), 3, p.streetBet());
        PixelArt.shadowText(g, String.valueOf(p.streetBet()), s.betX() + 30, s.betY() - 4, Theme.font(22),
                Theme.PAPER, Theme.SHADOW, 2);
    }

    private void drawTag(Graphics2D g, PokerTable table, Player p, int seat) {
        Seat s = SEATS[seat];
        String tag;
        String kickerLine = null;
        Color color = Theme.GOLD;
        HandOutcome o = table.outcome();
        if (showResult() && o.handOf(p) != null) {
            tag = o.handOf(p).name();
            kickerLine = o.kickerOf(p).map(k -> HandResult.word(k.rank()) + " kicker").orElse(null);
            boolean emphasised = inspectedSeat() >= 0 ? inspectedSeat() == seat : o.topPlayers().contains(p);
            color = emphasised ? Theme.GOLD : new Color(255, 255, 255, 170);
        } else {
            tag = p.lastAction();
            if (p.hasFolded()) {
                color = new Color(255, 255, 255, 150);
            }
        }
        if (tag == null || tag.isEmpty()) {
            return;
        }
        int maxW = s.tagAlign() == 1 ? 230 : 250;
        Font font = fitFont(g, tag, 26, maxW);
        drawAligned(g, tag, s.tagX(), s.tagY(), font, color, s.tagAlign());
        if (kickerLine != null) {
            drawAligned(g, kickerLine, s.tagX(), s.tagY() + 22, Theme.font(18), color, s.tagAlign());
        }
    }

    private static void drawAligned(Graphics2D g, String text, int x, int y, Font font, Color color, int align) {
        if (align == 1) {
            PixelArt.shadowText(g, text, x - PixelArt.textWidth(g, text, font), y, font, color, Theme.SHADOW, 2);
        } else {
            PixelArt.centeredShadowText(g, text, x, y, font, color, Theme.SHADOW, 2);
        }
    }

    // ---- board, pot, log ----

    private void drawBoard(Graphics2D g, PokerTable table, Set<Card> focus, Card kicker) {
        List<Card> board = table.board();
        boolean inHand = table.stage() != Stage.WAITING;
        // pass 0: normal and dimmed cards, pass 1: lifted cards on top
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 5; i++) {
                int x = BOARD_X + i * BOARD_STEP;
                if (i < board.size()) {
                    Card card = board.get(i);
                    CardState state = cardState(card, focus, kicker);
                    if (state.raised() != (pass == 1)) {
                        continue;
                    }
                    double flip = controller.flipProgress(card);
                    boolean faceUp = Double.isNaN(flip) || flip >= 0.5;
                    drawCard(g, card, faceUp, true, x, BOARD_Y, 2, state, flip);
                } else if (pass == 0 && inHand) {
                    PixelArt.notchedFrame(g, x, BOARD_Y, CardSprites.WIDTH, CardSprites.HEIGHT, PX, Theme.FELT_DARK);
                }
            }
        }
    }

    private void drawPot(Graphics2D g, PokerTable table) {
        int pot = table.collectedPot();
        if (table.stage() == Stage.HAND_OVER && !controller.isResultVisible() && table.outcome() != null) {
            pot = table.outcome().pot();
        }
        if (pot == 0 || (table.stage() == Stage.HAND_OVER && controller.isResultVisible())) {
            return;
        }
        String text = "POT " + pot;
        Font font = Theme.font(28);
        int total = 34 + PixelArt.textWidth(g, text, font);
        int x = WIDTH / 2 - total / 2;
        PixelArt.chip(g, x, 218, 3, Theme.CARD_RED);
        PixelArt.shadowText(g, text, x + 34, 241, font, Theme.GOLD, Theme.SHADOW, 2);
    }

    private void drawLog(Graphics2D g) {
        List<String> log = controller.visibleLog();
        int lines = Math.min(5, log.size());
        for (int i = 0; i < lines; i++) {
            String line = log.get(log.size() - lines + i);
            Color c = i == lines - 1 ? Theme.PAPER : new Color(255, 255, 255, 140);
            PixelArt.shadowText(g, line, 26, 532 + i * 22, fitFont(g, line, 17, 520), c, Theme.SHADOW, 1);
        }
    }

    private void drawHint(Graphics2D g, PokerTable table) {
        if (table.stage() != Stage.HAND_OVER || !controller.isResultVisible()) {
            return;
        }
        String hint;
        Color color = new Color(255, 255, 255, 170);
        if (controller.humanNeedsTokens()) {
            hint = "Out of chips!  Add tokens to keep playing";
            color = Theme.GOLD;
        } else if (showResult()) {
            hint = (inspectedSeat() >= 0 ? "Click again to show the best hand" : "Click a player's cards to inspect that hand")
                    + "   -   NEW HAND to play again";
        } else {
            hint = "Press NEW HAND to play again";
        }
        Font hf = fitFont(g, hint, 16, 540);
        PixelArt.shadowText(g, hint, WIDTH - 20 - PixelArt.textWidth(g, hint, hf), 628, hf, color, Theme.SHADOW, 1);
    }

    private void drawFlash(Graphics2D g) {
        String flash = controller.flash();
        if (flash == null) {
            return;
        }
        boolean on = (controller.now() / 200) % 2 == 0;
        Font f = Theme.font(64);
        int w = PixelArt.textWidth(g, flash, f);
        PixelArt.panel(g, WIDTH / 2 - w / 2 - 30, 294, w + 60, 92, 6, Theme.INK, on ? Theme.CARD_RED : Theme.GOLD);
        PixelArt.centeredShadowText(g, flash, WIDTH / 2, 362, f, on ? Theme.CARD_RED : Theme.GOLD, Theme.SHADOW, 3);
    }

    // ---- cards ----

    /** NORMAL during play; at showdown HIGHLIGHT (best hand), KICKER (deciding kicker) or DIM. */
    enum CardState {
        NORMAL, HIGHLIGHT, KICKER, DIM;

        boolean raised() {
            return this == HIGHLIGHT || this == KICKER;
        }
    }

    private static CardState cardState(Card card, Set<Card> focus, Card kicker) {
        if (focus.isEmpty()) {
            return CardState.NORMAL;
        }
        if (focus.contains(card)) {
            return CardState.HIGHLIGHT;
        }
        return card.equals(kicker) ? CardState.KICKER : CardState.DIM;
    }

    /**
     * Draws a card. {@code flip} is the flip animation progress (NaN = none): between 0 and 1
     * the sprite narrows to a sliver showing the back, then widens showing the face; just
     * after landing a few pixel sparkles fly off.
     */
    private static void drawCard(Graphics2D g, Card card, boolean faceUp, boolean darkBack, int x, int y, int scale,
                                 CardState state, double flip) {
        int w = CardSprites.SOURCE_WIDTH * scale;
        int h = CardSprites.SOURCE_HEIGHT * scale;
        BufferedImage back = darkBack ? CardSprites.backDark(scale) : CardSprites.backRed(scale);
        BufferedImage face = CardSprites.face(card, scale);

        if (!Double.isNaN(flip) && flip >= 0 && flip < 1) {
            double p = Math.floor(flip * 8) / 8.0; // 8 animation frames
            double width = p < 0.5 ? 1 - p * 2 : (p - 0.5) * 2;
            int step = 4 * scale;
            int cw = Math.max(step, (int) Math.round(w * width / step) * step);
            int hop = (int) (Math.sin(Math.PI * p) * 8 * scale) / (2 * scale) * (2 * scale);
            g.setColor(Theme.SHADOW);
            g.fillRect(x + (w - cw) / 2 + 4, y + 6, cw, h);
            g.drawImage(p < 0.5 ? back : face, x + (w - cw) / 2, y - hop, cw, h, null);
            return;
        }

        int px = 2 * scale;
        if (state == CardState.HIGHLIGHT) {
            int lift = scale == 1 ? 9 : 10;
            y -= lift;
            g.setColor(Theme.SHADOW);
            g.fillRect(x + 4 * scale, y + lift + 3 * scale, w, h - lift);
            PixelArt.notchedRect(g, x - 5 * scale, y - 5 * scale, w + 10 * scale, h + 10 * scale, px, Theme.INK);
            PixelArt.notchedRect(g, x - 3 * scale, y - 3 * scale, w + 6 * scale, h + 6 * scale, px, Theme.GOLD);
            sparkle(g, x - 11 * scale, y - 11 * scale, scale);
            sparkle(g, x + w + 5 * scale, y + h + 5 * scale, scale);
        } else if (state == CardState.KICKER) {
            int lift = scale == 1 ? 4 : 6;
            y -= lift;
            g.setColor(Theme.SHADOW);
            g.fillRect(x + 3 * scale, y + lift + 3 * scale, w, h - lift);
            PixelArt.notchedRect(g, x - 4 * scale, y - 4 * scale, w + 8 * scale, h + 8 * scale, px, Theme.INK);
            PixelArt.notchedRect(g, x - 2 * scale, y - 2 * scale, w + 4 * scale, h + 4 * scale, px, Theme.PAPER);
        } else {
            g.setColor(Theme.SHADOW);
            g.fillRect(x + 3 * scale, y + 3 * scale, w, h);
        }
        g.drawImage(faceUp ? face : back, x, y, null);
        if (state == CardState.DIM) {
            dim(g, x, y, w, h, 0.45f);
        }
        if (!Double.isNaN(flip) && flip >= 1 && flip < 1.6 && faceUp) {
            // landing sparkles drifting outwards in pixel steps
            int d = (int) ((flip - 1) / 0.6 * 4) * 4 * scale + 4 * scale;
            sparkle(g, x - d, y - d, scale);
            sparkle(g, x + w + d - 6 * scale, y - d, scale);
            sparkle(g, x - d, y + h + d - 6 * scale, scale);
            sparkle(g, x + w + d - 6 * scale, y + h + d - 6 * scale, scale);
        }
    }

    private static void dim(Graphics2D g, int x, int y, int w, int h, float alpha) {
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g.setColor(Theme.INK);
        g.fillRect(x, y, w, h);
        g.setComposite(old);
    }

    /** A pixel "twinkle" (plus sign). */
    private static void sparkle(Graphics2D g, int x, int y, int scale) {
        int p = 2 * scale;
        g.setColor(Theme.GOLD);
        g.fillRect(x + p, y, p, 3 * p);
        g.fillRect(x, y + p, 3 * p, p);
    }

    /** Largest font from {@code size} down to 14 that fits {@code text} into {@code maxWidth}. */
    private static Font fitFont(Graphics2D g, String text, int size, int maxWidth) {
        Font font = Theme.font(size);
        while (size > 14 && PixelArt.textWidth(g, text, font) > maxWidth) {
            font = Theme.font(--size);
        }
        return font;
    }
}
