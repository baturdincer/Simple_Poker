package simplepoker.engine;

import java.util.ArrayList;
import java.util.List;
import simplepoker.eval.HandEvaluator;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;

/** Builds a player's five-card hand: two hole cards plus the three board cards. */
public final class Showdown {
    private Showdown() {
    }

    public static HandResult handOf(List<Card> holeCards, List<Card> board) {
        List<Card> five = new ArrayList<>(5);
        five.addAll(holeCards);
        five.addAll(board);
        return HandEvaluator.evaluate(five);
    }
}
