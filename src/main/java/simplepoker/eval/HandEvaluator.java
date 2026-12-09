package simplepoker.eval;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import simplepoker.model.Card;

/**
 * Evaluates five-card poker hands.
 *
 * <p>The hand is reduced to rank groups ordered by size and then by rank, e.g.
 * K-K-K-5-5 becomes [K, 5] and 9-9-4-4-A becomes [9, 4, A]. The category plus those
 * ranks are packed into one {@code int} ({@code category << 20 | r1 << 16 | ... | r5}),
 * so comparing two hands is a single integer comparison.
 *
 * <p>Replaces the per-category methods of 1.0 ({@code royalFlush()} … {@code highcard()})
 * and fixes their bugs: the ace is always high (and low only in A-2-3-4-5), full houses
 * are detected, and tie-breaks use every relevant card.
 */
public final class HandEvaluator {
    private HandEvaluator() {
    }

    public static HandResult evaluate(List<Card> hand) {
        if (hand.size() != 5) {
            throw new IllegalArgumentException("A poker hand needs exactly 5 cards, got " + hand.size());
        }

        int[] counts = new int[Card.ACE + 1];
        boolean flush = true;
        for (Card card : hand) {
            counts[card.rank()]++;
            flush &= card.suit() == hand.get(0).suit();
        }

        // Rank groups: larger groups first, higher ranks first within the same size.
        int[] groupRanks = new int[5];
        int[] groupSizes = new int[5];
        int groups = 0;
        for (int size = 4; size >= 1; size--) {
            for (int rank = Card.ACE; rank >= 2; rank--) {
                if (counts[rank] == size) {
                    groupRanks[groups] = rank;
                    groupSizes[groups] = size;
                    groups++;
                }
            }
        }

        int straightHigh = 0;
        if (groups == 5) {
            if (groupRanks[0] - groupRanks[4] == 4) {
                straightHigh = groupRanks[0];
            } else if (groupRanks[0] == Card.ACE && groupRanks[1] == 5) {
                straightHigh = 5; // A-2-3-4-5, the ace plays low
            }
        }

        HandCategory category;
        if (straightHigh > 0 && flush) {
            category = straightHigh == Card.ACE ? HandCategory.ROYAL_FLUSH : HandCategory.STRAIGHT_FLUSH;
        } else if (groupSizes[0] == 4) {
            category = HandCategory.FOUR_OF_A_KIND;
        } else if (groupSizes[0] == 3 && groupSizes[1] == 2) {
            category = HandCategory.FULL_HOUSE;
        } else if (flush) {
            category = HandCategory.FLUSH;
        } else if (straightHigh > 0) {
            category = HandCategory.STRAIGHT;
        } else if (groupSizes[0] == 3) {
            category = HandCategory.THREE_OF_A_KIND;
        } else if (groupSizes[0] == 2 && groupSizes[1] == 2) {
            category = HandCategory.TWO_PAIR;
        } else if (groupSizes[0] == 2) {
            category = HandCategory.PAIR;
        } else {
            category = HandCategory.HIGH_CARD;
        }

        int score = category.ordinal();
        if (straightHigh > 0) {
            score = (score << 4) | straightHigh;
            score <<= 16;
        } else {
            for (int i = 0; i < 5; i++) {
                score = (score << 4) | (i < groups ? groupRanks[i] : 0);
            }
        }

        List<Card> ordered = orderCards(hand, counts, straightHigh == 5);
        return new HandResult(category, score, ordered, combination(category, ordered, groupRanks));
    }

    /** Orders cards by group size, then rank; in A-2-3-4-5 the ace goes last. */
    private static List<Card> orderCards(List<Card> hand, int[] counts, boolean wheel) {
        List<Card> ordered = new ArrayList<>(hand);
        Comparator<Card> bySize = Comparator.comparingInt(c -> counts[c.rank()]);
        Comparator<Card> byRank = Comparator.comparingInt(c -> wheel && c.rank() == Card.ACE ? 1 : c.rank());
        ordered.sort(bySize.reversed().thenComparing(byRank.reversed()).thenComparing(Card::suit));
        return ordered;
    }

    private static List<Card> combination(HandCategory category, List<Card> ordered, int[] groupRanks) {
        return switch (category) {
            case HIGH_CARD -> ordered.subList(0, 1);
            case PAIR -> withRanks(ordered, groupRanks[0], -1);
            case TWO_PAIR -> withRanks(ordered, groupRanks[0], groupRanks[1]);
            case THREE_OF_A_KIND, FOUR_OF_A_KIND -> withRanks(ordered, groupRanks[0], -1);
            default -> ordered; // straight, flush, full house and straight flushes use all five
        };
    }

    private static List<Card> withRanks(List<Card> ordered, int rankA, int rankB) {
        List<Card> result = new ArrayList<>(4);
        for (Card card : ordered) {
            if (card.rank() == rankA || card.rank() == rankB) {
                result.add(card);
            }
        }
        return result;
    }
}
