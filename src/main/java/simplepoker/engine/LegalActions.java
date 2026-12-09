package simplepoker.engine;

/**
 * What the player to act may do.
 *
 * @param callAmount chips needed to call (already capped by the stack, so a short call is all-in)
 * @param minTo      smallest legal total for a bet/raise (an all-in for less is allowed)
 * @param maxTo      largest legal total for a bet/raise (the player's whole stack)
 */
public record LegalActions(boolean canFold, boolean canCheck, boolean canCall, int callAmount,
                           boolean canBet, boolean canRaise, int minTo, int maxTo) {

    public static final LegalActions NONE = new LegalActions(false, false, false, 0, false, false, 0, 0);

    /** True if a bet or a raise is possible. */
    public boolean canWager() {
        return canBet || canRaise;
    }

    public boolean any() {
        return canFold || canCheck || canCall || canBet || canRaise;
    }
}
