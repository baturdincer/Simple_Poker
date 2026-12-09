package simplepoker.ui;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;

/**
 * The action bar under the table: betting actions, bet-size controls and simulation tokens.
 */
public final class ControlBar extends JPanel {
    public static final int HEIGHT = 150;

    private final GameController controller;
    final PixelButton fold = new PixelButton("FOLD", PixelButton.Style.DANGER);
    final PixelButton checkCall = new PixelButton("CHECK", PixelButton.Style.SECONDARY);
    final PixelButton betRaise = new PixelButton("BET", PixelButton.Style.PRIMARY);
    final PixelButton allIn = new PixelButton("ALL-IN", PixelButton.Style.DANGER);
    final PixelButton newHand = new PixelButton("NEW HAND", PixelButton.Style.PRIMARY);
    final PixelButton minus = new PixelButton("-", PixelButton.Style.SECONDARY);
    final PixelButton plus = new PixelButton("+", PixelButton.Style.SECONDARY);
    final PixelButton min = new PixelButton("MIN", PixelButton.Style.SECONDARY);
    final PixelButton halfPot = new PixelButton("1/2 POT", PixelButton.Style.SECONDARY);
    final PixelButton fullPot = new PixelButton("POT", PixelButton.Style.SECONDARY);
    final PixelButton add100 = new PixelButton("+100", PixelButton.Style.PRIMARY);
    final PixelButton add500 = new PixelButton("+500", PixelButton.Style.PRIMARY);
    final PixelButton addCustom = new PixelButton("+ CUSTOM", PixelButton.Style.PRIMARY);
    private final AmountBox amountBox = new AmountBox();
    private int promptedForHand = -1;

    public ControlBar(GameController controller) {
        super(null);
        this.controller = controller;
        setPreferredSize(new Dimension(TablePanel.WIDTH, HEIGHT));

        place(fold, 24, 18, 150, 60);
        place(checkCall, 186, 18, 250, 60);
        place(betRaise, 448, 18, 290, 60);
        place(allIn, 750, 18, 160, 60);
        place(newHand, 940, 18, 436, 60);

        place(minus, 96, 88, 52, 52);
        place(amountBox, 156, 88, 132, 48);
        place(plus, 296, 88, 52, 52);
        place(min, 362, 88, 96, 52);
        place(halfPot, 466, 88, 128, 52);
        place(fullPot, 602, 88, 96, 52);

        place(add100, 940, 88, 110, 52);
        place(add500, 1058, 88, 110, 52);
        place(addCustom, 1176, 88, 200, 52);
        for (PixelButton b : new PixelButton[] {minus, plus, min, halfPot, fullPot, add100, add500, addCustom}) {
            b.setFontSize(24);
        }

        fold.addActionListener(e -> controller.fold());
        checkCall.addActionListener(e -> controller.checkOrCall());
        betRaise.addActionListener(e -> controller.betOrRaise());
        allIn.addActionListener(e -> controller.allIn());
        newHand.addActionListener(e -> {
            if (controller.humanNeedsTokens()) {
                askForTokens();
            } else {
                controller.startHand();
            }
        });
        minus.addActionListener(e -> controller.stepAmount(-1));
        plus.addActionListener(e -> controller.stepAmount(1));
        min.addActionListener(e -> controller.setAmountToMin());
        halfPot.addActionListener(e -> controller.setAmountToPotFraction(0.5));
        fullPot.addActionListener(e -> controller.setAmountToPotFraction(1.0));
        add100.addActionListener(e -> controller.addTokens(100));
        add500.addActionListener(e -> controller.addTokens(500));
        addCustom.addActionListener(e -> TokenDialog.ask(this, "ADD TOKENS",
                "Simulation chips - add as many as you like.").ifPresent(controller::addTokens));
        controller.addListener(this::promptWhenBroke);

        refresh();
    }

    /** Opens the token screen once each time the human goes broke. */
    private void promptWhenBroke() {
        int hand = controller.table().handNumber();
        if (controller.humanNeedsTokens() && promptedForHand != hand && isShowing()) {
            promptedForHand = hand;
            SwingUtilities.invokeLater(this::askForTokens);
        }
    }

    void askForTokens() {
        TokenDialog.ask(this, "OUT OF CHIPS", "Add simulation tokens to keep playing.", 100, 500, 1000)
                .ifPresent(amount -> {
                    controller.addTokens(amount);
                    controller.startHand();
                });
    }

    private void place(JComponent c, int x, int y, int w, int h) {
        c.setBounds(x, y, w, h);
        add(c);
    }

    /** Updates labels and enabled states from the controller. */
    public void refresh() {
        LegalActions l = controller.humanActions();
        Player human = controller.human();
        int amount = controller.amount();

        fold.setEnabled(l.canFold());

        checkCall.setEnabled(l.canCheck() || l.canCall());
        if (l.canCall()) {
            checkCall.setText(l.callAmount() >= human.chips() ? "CALL ALL-IN" : "CALL " + l.callAmount());
        } else {
            checkCall.setText("CHECK");
        }

        betRaise.setEnabled(l.canWager());
        if (l.canBet()) {
            betRaise.setText(amount >= l.maxTo() ? "BET ALL-IN" : "BET " + amount);
        } else if (l.canRaise()) {
            betRaise.setText(amount >= l.maxTo() ? "RAISE ALL-IN" : "RAISE TO " + amount);
        } else {
            betRaise.setText("BET / RAISE");
        }

        allIn.setEnabled(l.canWager() || l.canCall());

        boolean broke = controller.humanNeedsTokens();
        newHand.setEnabled(broke || controller.canDealNextHand());
        newHand.setText(broke ? "ADD TOKENS TO PLAY" : controller.table().handNumber() == 0 ? "DEAL" : "NEW HAND");
        newHand.setHighlighted(broke || controller.table().outcome() != null && controller.canDealNextHand());
        boolean sizing = l.canWager();
        for (PixelButton b : new PixelButton[] {minus, plus, min, halfPot, fullPot}) {
            b.setEnabled(sizing);
        }
        minus.setEnabled(sizing && amount > l.minTo());
        plus.setEnabled(sizing && amount < l.maxTo());
        amountBox.setValue(sizing ? amount : 0);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        g.setColor(Theme.FELT_DEEP);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Theme.INK);
        g.fillRect(0, 0, getWidth(), 4);
        g.setColor(Theme.FELT_DARK);
        g.fillRect(0, 4, getWidth(), 4);

        Font label = Theme.font(22);
        PixelArt.shadowText(g, "BET", 24, 122, label, Theme.GOLD, Theme.SHADOW, 2);
        PixelArt.shadowText(g, "TOKENS", 826, 122, label, Theme.GOLD, Theme.SHADOW, 2);
    }

    /** Read-only display of the selected bet size. */
    private static final class AmountBox extends JComponent {
        private int value;

        void setValue(int value) {
            this.value = value;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics;
            PixelArt.panel(g, 0, 0, getWidth(), getHeight(), 4, value > 0 ? Theme.PAPER : Theme.FELT_DARK,
                    value > 0 ? Theme.INK : Theme.FELT_DEEP);
            if (value > 0) {
                String text = String.valueOf(value);
                Font f = Theme.font(26);
                FontMetrics fm = g.getFontMetrics(f);
                g.setFont(f);
                g.setColor(Theme.INK);
                g.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            }
        }
    }
}
