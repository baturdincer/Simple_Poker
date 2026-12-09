package simplepoker.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import simplepoker.engine.Showdown;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/**
 * Chance of winning against one random opponent hand (ties count as half a win).
 *
 * <p>With the three board cards known the opponent's 1,081 possible hole-card pairs are
 * enumerated exactly; before the flop the result is a Monte Carlo estimate.
 */
public final class EquityCalculator {
    private EquityCalculator() {
    }

    public static double equity(List<Card> hole, List<Card> board, Random random, int samples) {
        List<Card> rest = new ArrayList<>(Deck.standardCards());
        rest.removeAll(hole);
        rest.removeAll(board);
        return board.size() == 3 ? exactOnFlop(hole, board, rest) : monteCarloPreflop(hole, rest, random, samples);
    }

    private static double exactOnFlop(List<Card> hole, List<Card> board, List<Card> rest) {
        HandResult mine = Showdown.handOf(hole, board);
        double wins = 0;
        int total = 0;
        for (int i = 0; i < rest.size(); i++) {
            for (int j = i + 1; j < rest.size(); j++) {
                int cmp = mine.compareTo(Showdown.handOf(List.of(rest.get(i), rest.get(j)), board));
                wins += cmp > 0 ? 1 : cmp == 0 ? 0.5 : 0;
                total++;
            }
        }
        return wins / total;
    }

    private static double monteCarloPreflop(List<Card> hole, List<Card> rest, Random random, int samples) {
        Card[] pool = rest.toArray(new Card[0]);
        double wins = 0;
        for (int s = 0; s < samples; s++) {
            // partial Fisher-Yates: the first 5 cards become 2 opponent + 3 board cards
            for (int i = 0; i < 5; i++) {
                int j = i + random.nextInt(pool.length - i);
                Card t = pool[i];
                pool[i] = pool[j];
                pool[j] = t;
            }
            List<Card> board = List.of(pool[2], pool[3], pool[4]);
            int cmp = Showdown.handOf(hole, board).compareTo(Showdown.handOf(List.of(pool[0], pool[1]), board));
            wins += cmp > 0 ? 1 : cmp == 0 ? 0.5 : 0;
        }
        return wins / samples;
    }
}
