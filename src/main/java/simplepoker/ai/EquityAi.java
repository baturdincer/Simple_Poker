package simplepoker.ai;

import java.util.Random;
import simplepoker.engine.ActionType;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;

/**
 * A simple, balanced opponent that reacts to the strength of its hand.
 *
 * <ul>
 *   <li>Strength = equity against a random hand, plus a little noise so it is not predictable.</li>
 *   <li>Unopened: value-bets strong hands (60-100% pot), sometimes bets medium hands,
 *       bluffs about 8% of the time, otherwise checks.</li>
 *   <li>Facing a bet: raises very strong hands, calls when strength beats the pot odds,
 *       makes an occasional hero call, otherwise folds.</li>
 * </ul>
 */
public final class EquityAi implements AiStrategy {
    static final int SAMPLES = 600;
    private static final double NOISE = 0.08;
    private static final double BLUFF_RATE = 0.08;
    private static final double HERO_CALL_RATE = 0.04;

    private final Random random;

    public EquityAi(Random random) {
        this.random = random;
    }

    @Override
    public Decision decide(PokerTable table, Player me) {
        LegalActions legal = table.legalActions();
        double equity = EquityCalculator.equity(me.holeCards(), table.board(), random, SAMPLES);
        double strength = equity + (random.nextDouble() - 0.5) * NOISE;
        int pot = table.pot();

        if (legal.canCheck()) {
            if (legal.canWager()) {
                if (strength > 0.75) {
                    return wager(table, legal, pot, 0.6 + random.nextDouble() * 0.4);
                }
                if (strength > 0.6 && random.nextDouble() < 0.5) {
                    return wager(table, legal, pot, 0.5);
                }
                if (random.nextDouble() < BLUFF_RATE) {
                    return wager(table, legal, pot, 0.5);
                }
            }
            return Decision.of(ActionType.CHECK);
        }

        double potOdds = legal.callAmount() / (double) (pot + legal.callAmount());
        if (legal.canRaise() && strength > 0.78 && random.nextDouble() < 0.65) {
            return wager(table, legal, pot, 0.75);
        }
        if (strength >= potOdds + 0.04 || random.nextDouble() < HERO_CALL_RATE) {
            return Decision.of(ActionType.CALL);
        }
        return Decision.of(ActionType.FOLD);
    }

    /** A bet of about {@code fraction} × pot, or a raise of that size over the current bet. */
    private static Decision wager(PokerTable table, LegalActions legal, int pot, double fraction) {
        int size = (int) Math.round(pot * fraction);
        int to = legal.canBet() ? size : table.currentBet() + size;
        to = roundTo5(Math.max(legal.minTo(), Math.min(legal.maxTo(), to)), legal);
        return new Decision(legal.canBet() ? ActionType.BET : ActionType.RAISE, to);
    }

    private static int roundTo5(int amount, LegalActions legal) {
        if (amount == legal.maxTo() || amount == legal.minTo()) {
            return amount;
        }
        int rounded = Math.round(amount / 5f) * 5;
        return Math.max(legal.minTo(), Math.min(legal.maxTo(), rounded));
    }
}
