package simplepoker.eval;

import java.util.List;
import java.util.Optional;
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

    /**
     * The ranks that decide the hand, most important first, as packed in {@link #score}:
     * e.g. Two Pair K-K-5-5-9 gives [13, 5, 9, 0, 0]; a straight gives only its top card.
     */
    public int[] ranks() {
        return ranksOf(score);
    }

    static int[] ranksOf(int score) {
        int[] ranks = new int[5];
        for (int i = 0; i < 5; i++) {
            ranks[i] = (score >> (16 - 4 * i)) & 0xF;
        }
        return ranks;
    }

    /** How many of {@link #ranks()} belong to the combination itself; the rest are kickers. */
    private int combinationRanks() {
        return switch (category) {
            case HIGH_CARD, PAIR, THREE_OF_A_KIND, FOUR_OF_A_KIND -> 1;
            case TWO_PAIR -> 2;
            default -> 5;
        };
    }

    /**
     * The kicker that decided this hand against {@code other}: both hands have the same
     * combination (e.g. a pair of aces each) and the first differing card is a kicker.
     * Empty when the combination itself decides, when the hands are equal, or for hands
     * such as flushes and straights where all five cards are already the combination.
     */
    public Optional<Card> kickerAgainst(HandResult other) {
        if (other == null || category != other.category || score == other.score) {
            return Optional.empty();
        }
        int[] mine = ranks();
        int[] theirs = other.ranks();
        int i = 0;
        while (mine[i] == theirs[i]) {
            i++;
        }
        if (i < combinationRanks()) {
            return Optional.empty();
        }
        int rank = mine[i];
        return cards.stream().filter(c -> c.rank() == rank).findFirst();
    }

    /** A descriptive name, e.g. "Pair of Kings" or "Full House, Kings over Fives". */
    public String name() {
        int[] r = ranks();
        return switch (category) {
            case HIGH_CARD -> word(r[0]) + " High";
            case PAIR -> "Pair of " + plural(r[0]);
            case TWO_PAIR -> "Two Pair, " + plural(r[0]) + " and " + plural(r[1]);
            case THREE_OF_A_KIND -> "Three of a Kind, " + plural(r[0]);
            case STRAIGHT -> "Straight, " + word(r[0]) + " High";
            case FLUSH -> "Flush, " + word(r[0]) + " High";
            case FULL_HOUSE -> "Full House, " + plural(r[0]) + " over " + plural(r[1]);
            case FOUR_OF_A_KIND -> "Four of a Kind, " + plural(r[0]);
            case STRAIGHT_FLUSH -> "Straight Flush, " + word(r[0]) + " High";
            case ROYAL_FLUSH -> "Royal Flush";
        };
    }

    private static final String[] WORDS = {"", "", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight",
            "Nine", "Ten", "Jack", "Queen", "King", "Ace"};

    /** "Ace", "Ten", "Two". */
    public static String word(int rank) {
        return WORDS[rank];
    }

    /** "Aces", "Sixes", "Twos". */
    public static String plural(int rank) {
        return rank == 6 ? "Sixes" : WORDS[rank] + "s";
    }

    /** E.g. {@code "K♥ K♠ 5♦ 5♣"}. */
    public String combinationText() {
        return combination.stream().map(Card::shortName).collect(Collectors.joining(" "));
    }
}
