package simplepoker.engine;

/** Betting actions. An all-in is a call, bet or raise for the player's whole stack. */
public enum ActionType {
    FOLD,
    CHECK,
    CALL,
    /** Opening wager on a street; the amount is the total bet. */
    BET,
    /** Raise over the current bet; the amount is the total bet to raise to. */
    RAISE
}
