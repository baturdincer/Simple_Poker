package simplepoker.ai;

import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;

/** Chooses an action for a computer-controlled player whose turn it is. */
public interface AiStrategy {
    Decision decide(PokerTable table, Player me);
}
