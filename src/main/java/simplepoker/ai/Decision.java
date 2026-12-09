package simplepoker.ai;

import simplepoker.engine.ActionType;

/** An AI's chosen action; {@code amount} is the total bet for BET/RAISE. */
public record Decision(ActionType type, int amount) {
    public static Decision of(ActionType type) {
        return new Decision(type, 0);
    }
}
