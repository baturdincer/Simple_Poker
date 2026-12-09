package simplepoker.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** A standard 52-card deck that deals from the top after a shuffle. */
public final class Deck {
    private static final List<Card> STANDARD = buildStandard();

    private final List<Card> cards = new ArrayList<>(STANDARD);
    private final Random random;
    private int next;

    /** Creates a freshly shuffled deck. */
    public Deck(Random random) {
        this.random = random;
        shuffle();
    }

    private Deck(List<Card> topCards) {
        this.random = new Random(0);
        cards.removeAll(topCards);
        cards.addAll(0, topCards);
    }

    /** A deck that deals {@code topCards} first, in order, then the rest (for tests and replays). */
    public static Deck stacked(List<Card> topCards) {
        return new Deck(topCards);
    }

    /** Puts every card back and shuffles (Fisher-Yates via {@link Collections#shuffle}). */
    public void shuffle() {
        Collections.shuffle(cards, random);
        next = 0;
    }

    public Card deal() {
        if (next >= cards.size()) {
            throw new IllegalStateException("No cards are left in the deck.");
        }
        return cards.get(next++);
    }

    public int remaining() {
        return cards.size() - next;
    }

    /** All 52 cards in a fixed order (suit by suit, 2 to ace). */
    public static List<Card> standardCards() {
        return STANDARD;
    }

    private static List<Card> buildStandard() {
        List<Card> all = new ArrayList<>(52);
        for (Suit suit : Suit.values()) {
            for (int rank = 2; rank <= Card.ACE; rank++) {
                all.add(new Card(rank, suit));
            }
        }
        return List.copyOf(all);
    }
}
