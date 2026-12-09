package simplepoker.ui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.JComponent;
import simplepoker.engine.HandOutcome;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Stage;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;

/**
 * Draws the table in the 1.0 style: green felt, yellow Ink Free headline and the
 * pixel-art cards, now with name plates, chip stacks, the pot and a short action log.
 * Seat 0 (left) is the human player, seat 1 (right) the computer.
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

    private final GameController controller;

    public TablePanel(GameController controller) {
        this.controller = controller;
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        PokerTable table = controller.table();

        g.setColor(Theme.FELT);
        g.fillRect(0, 0, getWidth(), getHeight());
        PixelArt.notchedFrame(g, 16, 16, getWidth() - 32, getHeight() - 32, PX, Theme.FELT_DARK);

        drawHeadline(g, table);
        List<Player> players = table.players();
        for (int seat = 0; seat < 2; seat++) {
            Player p = players.get(seat);
            drawNameplate(g, table, p, seat);
            drawHoleCards(g, table, p, seat);
            drawBet(g, table, p, seat);
            drawTag(g, table, p, seat);
        }
        drawBoard(g, table);
        drawPot(g, table);
        drawLog(g, table);
    }

    // ---- headline ----

    private void drawHeadline(Graphics2D g, PokerTable table) {
        String title;
        String sub;
        HandOutcome o = table.outcome();
        if (table.stage() == Stage.WAITING) {
            title = "Simple Poker";
            sub = "";
        } else if (table.stage() == Stage.HAND_OVER && o != null) {
            title = resultTitle(o);
            sub = resultSubline(o, table);
        } else if (controller.isHumanTurn()) {
            title = "Your move";
            LegalActions l = table.legalActions();
            String street = table.stage() == Stage.PREFLOP ? "Pre-flop" : "Flop";
            sub = street + "  -  " + (l.canCall() ? "To call: " + l.callAmount() : "Check or bet");
        } else {
            Player p = table.toAct();
            title = (p == null ? "Dealer" : p.name()) + " is thinking...";
            sub = table.stage() == Stage.PREFLOP ? "Pre-flop" : "Flop";
        }
        PixelArt.centeredShadowText(g, title, WIDTH / 2, 84, Theme.fontFor(title, 50), Theme.GOLD, Theme.SHADOW, 3);
        if (!sub.isEmpty()) {
            PixelArt.centeredShadowText(g, sub, WIDTH / 2, 128, Theme.fontFor(sub, 26), Theme.PAPER, Theme.SHADOW, 2);
        }
    }

    static String resultTitle(HandOutcome o) {
        if (o.isSplit()) {
            return "Split pot";
        }
        return o.winners().get(0).name() + " wins " + o.pot();
    }

    String resultSubline(HandOutcome o, PokerTable table) {
        if (o.byFold()) {
            return o.folder().name() + " folded";
        }
        HandResult h = o.winningHand();
        if (o.isSplit()) {
            return h.category().displayName() + "  -  " + (o.pot() / 2) + " each";
        }
        return "with " + h.category().displayName();
    }

    // ---- players ----

    private void drawNameplate(Graphics2D g, PokerTable table, Player p, int seat) {
        int cx = groupCenter(seat);
        int x = cx - PLATE_W / 2;
        boolean active = table.toAct() == p;
        PixelArt.panel(g, x, PLATE_Y, PLATE_W, PLATE_H, PX, Theme.FELT_DARK, active ? Theme.GOLD : Theme.INK);

        String name = p.name() + (p.isHuman() ? " (you)" : "");
        Font nameFont = Theme.font(26);
        g.setFont(nameFont);
        g.setColor(active ? Theme.GOLD : Theme.PAPER);
        g.drawString(name, x + 18, PLATE_Y + 34);

        PixelArt.chip(g, x + 18, PLATE_Y + 44, 3, Theme.CARD_RED);
        g.setFont(Theme.font(24));
        g.setColor(Theme.PAPER);
        g.drawString(String.valueOf(p.chips()), x + 50, PLATE_Y + 66);
        if (p.pendingTokens() > 0) {
            String pending = "+" + p.pendingTokens() + " next hand";
            g.setFont(Theme.font(18));
            g.setColor(Theme.GOLD);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(pending, x + PLATE_W - 16 - fm.stringWidth(pending), PLATE_Y + 66);
        }

        if (table.buttonPlayer() == p && table.stage() != Stage.WAITING) {
            int bx = x + PLATE_W - 22;
            int by = PLATE_Y - 16;
            PixelArt.disc(g, bx, by, 8, 4, Theme.INK);
            PixelArt.disc(g, bx + 4, by + 4, 6, 4, Theme.PAPER);
            g.setFont(Theme.font(18));
            g.setColor(Theme.INK);
            FontMetrics fm = g.getFontMetrics();
            g.drawString("D", bx + 16 - fm.stringWidth("D") / 2, by + 22);
        }
    }

    private void drawHoleCards(Graphics2D g, PokerTable table, Player p, int seat) {
        List<Card> hole = p.holeCards();
        boolean reveal = p.isHuman() || isShowdown(table);
        for (int i = 0; i < hole.size(); i++) {
            int x = HOLE_X[seat] + i * FAN_DX;
            int y = HOLE_Y + i * FAN_DY;
            BufferedImage img = reveal ? CardSprites.face(hole.get(i)) : CardSprites.backRed();
            drawCard(g, img, x, y, p.hasFolded());
        }
    }

    private void drawBet(Graphics2D g, PokerTable table, Player p, int seat) {
        if (!table.stage().isBetting() || p.streetBet() == 0) {
            return;
        }
        int cx = BET_CX[seat];
        PixelArt.chipStack(g, cx - 12, 462, 3, p.streetBet());
        String text = String.valueOf(p.streetBet());
        PixelArt.centeredShadowText(g, text, cx, 496, Theme.font(24), Theme.PAPER, Theme.SHADOW, 2);
    }

    private void drawTag(Graphics2D g, PokerTable table, Player p, int seat) {
        String tag;
        Color color = Theme.GOLD;
        HandOutcome o = table.outcome();
        if (isShowdown(table)) {
            HandResult h = o.handOf(p);
            tag = h.category().displayName();
            color = o.isWinner(p) ? Theme.GOLD : Theme.PAPER;
        } else {
            tag = p.lastAction();
        }
        if (tag != null && !tag.isEmpty()) {
            PixelArt.centeredShadowText(g, tag, groupCenter(seat), TAG_Y, Theme.font(28), color, Theme.SHADOW, 2);
        }
    }

    // ---- board, pot, log ----

    private void drawBoard(Graphics2D g, PokerTable table) {
        List<Card> board = table.board();
        for (int i = 0; i < 3; i++) {
            int x = BOARD_X + i * (CW + BOARD_GAP);
            if (i < board.size()) {
                drawCard(g, CardSprites.face(board.get(i)), x, BOARD_Y, false);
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
        FontMetrics fm = g.getFontMetrics(font);
        int total = 30 + fm.stringWidth(text);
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
            PixelArt.centeredShadowText(g, line, WIDTH / 2, 534 + i * 30, Theme.fontFor(line, 20), c, Theme.SHADOW, 2);
        }
    }

    // ---- helpers ----

    static boolean isShowdown(PokerTable table) {
        return table.stage() == Stage.HAND_OVER && table.outcome() != null && !table.outcome().byFold();
    }

    static int groupCenter(int seat) {
        return HOLE_X[seat] + (CW + FAN_DX) / 2;
    }

    static void drawCard(Graphics2D g, BufferedImage img, int x, int y, boolean dim) {
        g.setColor(Theme.SHADOW);
        g.fillRect(x + 6, y + 6, CW, CH);
        g.drawImage(img, x, y, null);
        if (dim) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            g.setColor(Theme.INK);
            g.fillRect(x, y, CW, CH);
            g.setComposite(old);
        }
    }
}
