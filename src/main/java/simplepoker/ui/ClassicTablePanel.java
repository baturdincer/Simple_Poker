package simplepoker.ui;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.JComponent;
import simplepoker.engine.Showdown;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/**
 * The 1.0 screen on top of the new layers: one hand is dealt (two cards per player and
 * three on the board), evaluated with {@code HandEvaluator}, and the winner is shown.
 */
public final class ClassicTablePanel extends JComponent {
    private final List<Card> player1 = new ArrayList<>();
    private final List<Card> player2 = new ArrayList<>();
    private final List<Card> board = new ArrayList<>();
    private final String headline;

    public ClassicTablePanel(Random random) {
        setPreferredSize(new Dimension(1400, 750));
        Deck deck = new Deck(random);
        for (int i = 0; i < 2; i++) {
            player1.add(deck.deal());
            player2.add(deck.deal());
        }
        for (int i = 0; i < 3; i++) {
            board.add(deck.deal());
        }
        HandResult h1 = Showdown.handOf(player1, board);
        HandResult h2 = Showdown.handOf(player2, board);
        if (h1.beats(h2)) {
            headline = "Player 1 wins with " + h1.category().displayName();
        } else if (h2.beats(h1)) {
            headline = "Player 2 wins with " + h2.category().displayName();
        } else {
            headline = "Split pot - " + h1.category().displayName();
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        g.setColor(Theme.FELT);
        g.fillRect(0, 0, getWidth(), getHeight());
        PixelArt.centeredShadowText(g, headline, getWidth() / 2, 180, Theme.font(50), Theme.GOLD, Theme.SHADOW, 3);

        g.drawImage(CardSprites.face(player1.get(0)), 120, 300, null);
        g.drawImage(CardSprites.face(player1.get(1)), 168, 340, null);
        for (int i = 0; i < 3; i++) {
            g.drawImage(CardSprites.face(board.get(i)), 476 + i * 156, 300, null);
        }
        g.drawImage(CardSprites.face(player2.get(0)), 1104, 300, null);
        g.drawImage(CardSprites.face(player2.get(1)), 1152, 340, null);
    }
}
