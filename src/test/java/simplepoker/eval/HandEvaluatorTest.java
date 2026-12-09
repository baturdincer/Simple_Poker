package simplepoker.eval;

import static simplepoker.Cards.cards;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import simplepoker.Check;
import simplepoker.model.Card;
import simplepoker.model.Deck;

public final class HandEvaluatorTest {
    private HandEvaluatorTest() {
    }

    public static void run() {
        Check.group("HandEvaluator: categories");
        category("As Ks Qs Js 10s", HandCategory.ROYAL_FLUSH);
        category("9h 10h Jh Qh Kh", HandCategory.STRAIGHT_FLUSH);
        category("Ad 2d 3d 4d 5d", HandCategory.STRAIGHT_FLUSH);
        category("7c 7d 7h 7s 2c", HandCategory.FOUR_OF_A_KIND);
        category("Ks Kh Kd 5s 5h", HandCategory.FULL_HOUSE);
        category("2c 4c 7c 9c Kc", HandCategory.FLUSH);
        category("As 10h Jd Qc Ks", HandCategory.STRAIGHT);
        category("As 2h 3d 4c 5s", HandCategory.STRAIGHT);
        category("5s 5h 5d 2c 9s", HandCategory.THREE_OF_A_KIND);
        category("4s 4h 7d 9c 9s", HandCategory.TWO_PAIR);
        category("8s 8h Ad 5c 3s", HandCategory.PAIR);
        category("2c 5d 8h 10s Kc", HandCategory.HIGH_CARD);
        category("Qs Ks As 2h 3d", HandCategory.HIGH_CARD); // no wrap-around straight

        Check.group("HandEvaluator: comparisons (1.0 bug cases included)");
        beats("5s 5h 5d 2c 9s", "Qs Qh Qd 3c 7s", false);  // 1.0 read P2's trips from P1
        beats("As 10h Jd Qc Ks", "9h 10d Jc Qs Kh", true);  // broadway beats king-high
        beats("2c 3h 4d 5c 6h", "As 2h 3d 4c 5s", true);    // wheel is the lowest straight
        beats("As Ah Ad Ac 2s", "Ks Kh Kd Kc 3s", true);    // ace quads
        beats("Ah 3h 6h 8h 10h", "Ks Qs 9s 7s 4s", true);   // ace-high flush
        beats("As Ah Kd Kc 3s", "Ad Ac Qd Qc Js", true);    // two pair, second pair decides
        beats("4s 4h 7d 9c 9s", "4d 4c 7h 9d 9h", null);    // exact tie
        beats("8s 8h Ad 5c 3s", "8d 8c Kd Qc Js", true);    // ace kicker
        beats("Ks Kh Kd 5s 5h", "2c 4c 7c 9c Kc", true);    // full house beats flush (1.0: never found)

        Check.group("HandEvaluator: combination cards");
        combo("Ks Kh 2d 5c 9s", "Ks Kh");
        combo("4s 4h 7d 9c 9s", "9s 9c 4s 4h");
        combo("7c 7d 7h 7s 2c", "7s 7h 7d 7c");
        combo("As 2h 3d 4c 5s", "5s 4c 3d 2h As");
        combo("2c 5d 8h 10s Kc", "Kc");
        combo("Ks Kh Kd 5s 5h", "Ks Kh Kd 5s 5h");

        Check.group("HandEvaluator: all 2,598,960 hands");
        exhaustive();
    }

    private static void category(String hand, HandCategory expected) {
        Check.equal(expected, HandEvaluator.evaluate(cards(hand)).category(), hand);
    }

    /** {@code expected}: true = first wins, false = second wins, null = tie. */
    private static void beats(String a, String b, Boolean expected) {
        int cmp = HandEvaluator.evaluate(cards(a)).compareTo(HandEvaluator.evaluate(cards(b)));
        Boolean actual = cmp > 0 ? Boolean.TRUE : cmp < 0 ? Boolean.FALSE : null;
        Check.equal(expected, actual, a + " vs " + b);
    }

    private static void combo(String hand, String expected) {
        Check.equal(cards(expected), HandEvaluator.evaluate(cards(hand)).combination(), "combination of " + hand);
    }

    private static void exhaustive() {
        List<Card> deck = Deck.standardCards();
        long[] counts = new long[HandCategory.values().length];
        Set<Integer> scores = new HashSet<>();
        Card[] five = new Card[5];
        for (int a = 0; a < 52; a++) {
            five[0] = deck.get(a);
            for (int b = a + 1; b < 52; b++) {
                five[1] = deck.get(b);
                for (int c = b + 1; c < 52; c++) {
                    five[2] = deck.get(c);
                    for (int d = c + 1; d < 52; d++) {
                        five[3] = deck.get(d);
                        for (int e = d + 1; e < 52; e++) {
                            five[4] = deck.get(e);
                            HandResult r = HandEvaluator.evaluate(List.of(five));
                            counts[r.category().ordinal()]++;
                            scores.add(r.score());
                        }
                    }
                }
            }
        }
        long[] expected = {1302540, 1098240, 123552, 54912, 10200, 5108, 3744, 624, 36, 4};
        for (HandCategory cat : HandCategory.values()) {
            Check.equal(expected[cat.ordinal()], counts[cat.ordinal()], cat.displayName() + " count");
        }
        Check.equal(7462, scores.size(), "distinct hand strengths");
    }
}
