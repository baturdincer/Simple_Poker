package simplepoker.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import simplepoker.eval.HandEvaluator;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/**
 * Monte Carlo estimate of the chance to win against {@code opponents} random hands in
 * Texas Hold'em: the unknown board cards and the opponents' hole cards are dealt at random
 * many times. A tie with k other players counts as 1/(k+1) of a win.
 */
public final class EquityCalculator {
    private EquityCalculator() {
    }

    public static double equity(List<Card> hole, List<Card> board, int opponents, Random random, int samples) {
        if (opponents < 1) {
            return 1.0;
        }
        List<Card> rest = new ArrayList<>(Deck.standardCards());
        rest.removeAll(hole);
        rest.removeAll(board);
        int n = rest.size();
        int[] restRank = new int[n];
        int[] restSuit = new int[n];
        for (int i = 0; i < n; i++) {
            restRank[i] = rest.get(i).rank();
            restSuit[i] = rest.get(i).suit().ordinal();
        }
        int missing = 5 - board.size();
        int draw = missing + 2 * opponents;

        // my seven cards: hole + known board + room for the missing board cards
        int[] myRank = new int[7];
        int[] mySuit = new int[7];
        int k = 0;
        for (Card c : hole) {
            myRank[k] = c.rank();
            mySuit[k++] = c.suit().ordinal();
        }
        for (Card c : board) {
            myRank[k] = c.rank();
            mySuit[k++] = c.suit().ordinal();
        }
        int[] oppRank = new int[7];
        int[] oppSuit = new int[7];
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }

        double wins = 0;
        for (int s = 0; s < samples; s++) {
            // partial Fisher-Yates: the first `draw` entries are the dealt unknown cards
            for (int i = 0; i < draw; i++) {
                int j = i + random.nextInt(n - i);
                int t = order[i];
                order[i] = order[j];
                order[j] = t;
            }
            for (int i = 0; i < missing; i++) {
                myRank[2 + board.size() + i] = restRank[order[i]];
                mySuit[2 + board.size() + i] = restSuit[order[i]];
            }
            int mine = HandEvaluator.bestScore(myRank, mySuit, 7);
            // opponents share the board (positions 2..6 of my arrays)
            System.arraycopy(myRank, 2, oppRank, 2, 5);
            System.arraycopy(mySuit, 2, oppSuit, 2, 5);
            boolean lost = false;
            int ties = 0;
            for (int o = 0; o < opponents && !lost; o++) {
                int a = order[missing + 2 * o];
                int b = order[missing + 2 * o + 1];
                oppRank[0] = restRank[a];
                oppSuit[0] = restSuit[a];
                oppRank[1] = restRank[b];
                oppSuit[1] = restSuit[b];
                int theirs = HandEvaluator.bestScore(oppRank, oppSuit, 7);
                if (theirs > mine) {
                    lost = true;
                } else if (theirs == mine) {
                    ties++;
                }
            }
            if (!lost) {
                wins += 1.0 / (ties + 1);
            }
        }
        return wins / samples;
    }
}
