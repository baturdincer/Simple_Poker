package simplepoker.model;

import java.util.Objects;

/**
 * An immutable playing card. Ranks run from 2 to 14 so that the ace is always
 * the highest rank; the ace-low straight (A-2-3-4-5) is handled by the evaluator.
 *
 * <p>Unlike the 1.0 {@code Card}, this class no longer loads its own image; images are
 * loaded once and cached by the UI ({@code CardSprites}).
 */
public record Card(int rank, Suit suit) {
    public static final int JACK = 11;
    public static final int QUEEN = 12;
    public static final int KING = 13;
    public static final int ACE = 14;

    public Card {
        if (rank < 2 || rank > ACE) {
            throw new IllegalArgumentException("Illegal card rank: " + rank);
        }
        Objects.requireNonNull(suit, "suit");
    }

    /** Short rank label: 2-10, J, Q, K, A. */
    public String rankLabel() {
        return switch (rank) {
            case JACK -> "J";
            case QUEEN -> "Q";
            case KING -> "K";
            case ACE -> "A";
            default -> Integer.toString(rank);
        };
    }

    public String rankName() {
        return switch (rank) {
            case JACK -> "Jack";
            case QUEEN -> "Queen";
            case KING -> "King";
            case ACE -> "Ace";
            default -> Integer.toString(rank);
        };
    }

    /** Compact form such as {@code K♥} or {@code 10♠}. */
    public String shortName() {
        return rankLabel() + suit.symbol();
    }

    /** Base name of the sprite in {@code /Cards}, e.g. {@code 1S} for the ace of spades. */
    public String imageName() {
        return (rank == ACE ? 1 : rank) + String.valueOf(suit.letter());
    }

    @Override
    public String toString() {
        return rankName() + " of " + suit.displayName();
    }
}
