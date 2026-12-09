package simplepoker.eval;

import java.util.List;
import java.util.stream.Collectors;
import simplepoker.model.Card;

/**
 * The value of a five-card hand.
 *
 * @param category    the hand category
 * @param score       totally ordered strength: higher wins, equal means a split pot
 * @param cards       the five cards, ordered by importance (groups first, then kickers)
 * @param combination the cards that make up the category (e.g. the two pairs of a Two Pair,
 *                    all five cards of a Flush, the single top card of a High Card)
 */
public record HandResult(HandCategory category, int score, List<Card> cards, List<Card> combination)
        implements Comparable<HandResult> {

    public HandResult {
        cards = List.copyOf(cards);
        combination = List.copyOf(combination);
    }

    @Override
    public int compareTo(HandResult other) {
        return Integer.compare(score, other.score);
    }

    public boolean beats(HandResult other) {
        return score > other.score;
    }

    /** E.g. {@code "K♥ K♠ 5♦ 5♣"}. */
    public String combinationText() {
        return combination.stream().map(Card::shortName).collect(Collectors.joining(" "));
    }
}
