package simplepoker.engine;

import java.util.ArrayList;
import java.util.List;
import simplepoker.eval.HandEvaluator;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;

/** A player's best five-card hand from the two hole cards and the board (three to five cards). */
public final class Showdown {
    private Showdown() {
    }

    public static HandResult handOf(List<Card> holeCards, List<Card> board) {
        List<Card> cards = new ArrayList<>(7);
        cards.addAll(holeCards);
        cards.addAll(board);
        return HandEvaluator.best(cards);
    }
}
