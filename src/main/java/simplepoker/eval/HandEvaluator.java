package simplepoker.eval;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import simplepoker.model.Card;

/**
 * Evaluates poker hands: five cards directly, or the best five of six or seven cards
 * (Texas Hold'em: two hole cards plus up to five board cards).
 *
 * <p>The hand is reduced to rank groups ordered by size and then by rank, e.g.
 * K-K-K-5-5 becomes [K, 5] and 9-9-4-4-A becomes [9, 4, A]. The category plus those
 * ranks are packed into one {@code int} ({@code category << 20 | r1 << 16 | ... | r5}),
 * so comparing two hands is a single integer comparison.
 *
 * <p>{@link #bestScore} computes only that number, without allocating results; the
 * computer players use it thousands of times per decision.
 */
public final class HandEvaluator {
    private static final int[][] COMBOS_6 = combinations(6);
    private static final int[][] COMBOS_7 = combinations(7);

    private HandEvaluator() {
    }

    /** Evaluates exactly five cards. */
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
        int score = score(counts, flush);
        HandCategory category = HandCategory.values()[score >>> 20];
        boolean wheel = category.isStraight() && ((score >>> 16) & 0xF) == 5;
        List<Card> ordered = orderCards(hand, counts, wheel);
        return new HandResult(category, score, ordered, combination(category, ordered, HandResult.ranksOf(score)));
    }

    /** The best five-card hand out of five, six or seven cards. */
    public static HandResult best(List<Card> cards) {
        int n = cards.size();
        if (n == 5) {
            return evaluate(cards);
        }
        if (n < 5 || n > 7) {
            throw new IllegalArgumentException("Need 5 to 7 cards, got " + n);
        }
        int[] ranks = new int[n];
        int[] suits = new int[n];
        for (int i = 0; i < n; i++) {
            ranks[i] = cards.get(i).rank();
            suits[i] = cards.get(i).suit().ordinal();
        }
        int[] best = null;
        int bestScore = -1;
        int[] counts = new int[Card.ACE + 1];
        for (int[] c : n == 6 ? COMBOS_6 : COMBOS_7) {
            int s = score5(ranks, suits, c, counts);
            if (s > bestScore) {
                bestScore = s;
                best = c;
            }
        }
        List<Card> five = new ArrayList<>(5);
        for (int i : best) {
            five.add(cards.get(i));
        }
        return evaluate(five);
    }

    /**
     * Score of the best five of the first {@code n} cards (5 to 7), given as rank (2-14) and
     * suit (0-3) arrays. Equal to {@code best(...).score()}.
     */
    public static int bestScore(int[] ranks, int[] suits, int n) {
        int[] counts = new int[Card.ACE + 1];
        if (n == 5) {
            return score5(ranks, suits, new int[] {0, 1, 2, 3, 4}, counts);
        }
        int best = 0;
        for (int[] c : n == 6 ? COMBOS_6 : COMBOS_7) {
            best = Math.max(best, score5(ranks, suits, c, counts));
        }
        return best;
    }

    private static int score5(int[] ranks, int[] suits, int[] idx, int[] counts) {
        Arrays.fill(counts, 0);
        int suit = suits[idx[0]];
        boolean flush = true;
        for (int i : idx) {
            counts[ranks[i]]++;
            flush &= suits[i] == suit;
        }
        return score(counts, flush);
    }

    /** Packs category and deciding ranks from rank counts; see the class comment. */
    private static int score(int[] counts, boolean flush) {
        int packed = 0;
        int groups = 0;
        int size0 = 0;
        int size1 = 0;
        for (int size = 4; size >= 1; size--) {
            for (int rank = Card.ACE; rank >= 2; rank--) {
                if (counts[rank] == size) {
                    packed = (packed << 4) | rank;
                    if (groups == 0) {
                        size0 = size;
                    } else if (groups == 1) {
                        size1 = size;
                    }
                    groups++;
                }
            }
        }
        packed <<= 4 * (5 - groups);

        int straightHigh = 0;
        if (groups == 5) {
            int top = (packed >>> 16) & 0xF;
            int low = packed & 0xF;
            if (top - low == 4) {
                straightHigh = top;
            } else if (top == Card.ACE && ((packed >>> 12) & 0xF) == 5) {
                straightHigh = 5; // A-2-3-4-5, the ace plays low
            }
        }

        HandCategory category;
        if (straightHigh > 0 && flush) {
            category = straightHigh == Card.ACE ? HandCategory.ROYAL_FLUSH : HandCategory.STRAIGHT_FLUSH;
        } else if (size0 == 4) {
            category = HandCategory.FOUR_OF_A_KIND;
        } else if (size0 == 3 && size1 == 2) {
            category = HandCategory.FULL_HOUSE;
        } else if (flush) {
            category = HandCategory.FLUSH;
        } else if (straightHigh > 0) {
            category = HandCategory.STRAIGHT;
        } else if (size0 == 3) {
            category = HandCategory.THREE_OF_A_KIND;
        } else if (size0 == 2 && size1 == 2) {
            category = HandCategory.TWO_PAIR;
        } else if (size0 == 2) {
            category = HandCategory.PAIR;
        } else {
            category = HandCategory.HIGH_CARD;
        }
        if (straightHigh > 0) {
            return category.ordinal() << 20 | straightHigh << 16;
        }
        return category.ordinal() << 20 | packed;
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
            case PAIR, THREE_OF_A_KIND, FOUR_OF_A_KIND -> withRanks(ordered, groupRanks[0], -1);
            case TWO_PAIR -> withRanks(ordered, groupRanks[0], groupRanks[1]);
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

    /** All 5-element index subsets of {0..n-1}. */
    private static int[][] combinations(int n) {
        List<int[]> result = new ArrayList<>();
        for (int a = 0; a < n; a++) {
            for (int b = a + 1; b < n; b++) {
                for (int c = b + 1; c < n; c++) {
                    for (int d = c + 1; d < n; d++) {
                        for (int e = d + 1; e < n; e++) {
                            result.add(new int[] {a, b, c, d, e});
                        }
                    }
                }
            }
        }
        return result.toArray(new int[0][]);
    }
}
