package simplepoker.ai;

import java.util.Random;
import simplepoker.engine.ActionType;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Stage;

/**
 * A computer player that reacts to the strength of its hand, with some randomness.
 *
 * <ul>
 *   <li>Strength = chance to beat the other players still in the hand (Monte Carlo), plus
 *       random noise, compared with a fair share (1 / players in the hand).</li>
 *   <li>Strong hands bet or raise (and are sometimes slow-played), medium hands bet now
 *       and then, weak hands check or fold.</li>
 *   <li>Calls when the strength beats the pot odds (more readily early in the hand, when
 *       more cards are to come), with an occasional hero call.</li>
 *   <li>Bluffs: bets or raises weak hands at the personality's bluff rate, more often
 *       against few opponents and on the river.</li>
 * </ul>
 */
public final class BotAi implements AiStrategy {
    static final int SAMPLES = 500;

    private final Random random;
    private final Personality personality;

    public BotAi(Random random, Personality personality) {
        this.random = random;
        this.personality = personality;
    }

    public Personality personality() {
        return personality;
    }

    @Override
    public Decision decide(PokerTable table, Player me) {
        LegalActions legal = table.legalActions();
        int opponents = table.playersInHand().size() - 1;
        double equity = EquityCalculator.equity(me.holeCards(), table.board(), opponents, random, SAMPLES);
        double strength = Math.max(0, equity + random.nextGaussian() * 0.05);
        double edge = strength * (opponents + 1); // 1.0 = an average hand
        double loose = personality.looseness();
        double aggression = personality.aggression();
        Stage street = table.stage();
        int pot = table.pot();
        double bluff = personality.bluffRate() * (opponents == 1 ? 1.5 : opponents == 2 ? 1.0 : 0.5)
                * (street == Stage.RIVER ? 1.4 : 1.0);

        if (legal.canCheck()) {
            if (legal.canWager()) {
                if (edge > 1.9 - loose * 0.3) {
                    if (street != Stage.RIVER && random.nextDouble() < 0.15) {
                        return Decision.of(ActionType.CHECK); // slow-play
                    }
                    return wager(table, legal, between(0.55, 0.55 + 0.45 * aggression));
                }
                if (edge > 1.3 - loose * 0.3 && random.nextDouble() < aggression * 0.6) {
                    return wager(table, legal, between(0.4, 0.65));
                }
                if (random.nextDouble() < bluff) {
                    return wager(table, legal, between(0.5, 0.8));
                }
            }
            return Decision.of(ActionType.CHECK);
        }

        int call = legal.callAmount();
        double potOdds = call / (double) (pot + call);
        // big bets come from strong hands: the bigger the bet, the more strength it takes
        double pressure = Math.min(1, 2.0 * call / pot);
        boolean unraisedPreflop = street == Stage.PREFLOP && table.currentBet() == PokerTable.BIG_BLIND;

        if (legal.canRaise()) {
            if (unraisedPreflop && edge > 1.5 - loose * 0.3 && random.nextDouble() < 0.5 + aggression * 0.4) {
                int to = (int) Math.round(PokerTable.BIG_BLIND * between(2.5, 3.5));
                return raiseTo(legal, to);
            }
            if (edge > 2.1 - loose * 0.3 + pressure * 0.5 && random.nextDouble() < 0.4 + aggression * 0.5) {
                if (equity > 0.9 && random.nextDouble() < 0.3) {
                    return new Decision(ActionType.RAISE, legal.maxTo());
                }
                return wager(table, legal, between(0.7, 1.1));
            }
            if (opponents <= 2 && pressure < 0.6 && random.nextDouble() < bluff * 0.35) {
                return wager(table, legal, between(0.7, 1.0)); // bluff raise
            }
        }

        // cards to come make cheap calls attractive, but not when the call is most of the stack
        boolean committing = call >= me.chips() / 2;
        double implied = committing ? 1.0 : street == Stage.PREFLOP ? 0.65 : street == Stage.FLOP ? 0.85 : 1.0;
        double required = potOdds * implied * (1.05 - loose * 0.35) + 0.12 * pressure;
        if (strength >= required) {
            return Decision.of(ActionType.CALL);
        }
        if (call <= pot / 2 && random.nextDouble() < 0.03 + loose * 0.04) {
            return Decision.of(ActionType.CALL); // hero call
        }
        return Decision.of(ActionType.FOLD);
    }

    private double between(double low, double high) {
        return low + random.nextDouble() * (high - low);
    }

    /** A bet of {@code fraction} × pot, or a raise of that much over the call. */
    private static Decision wager(PokerTable table, LegalActions legal, double fraction) {
        int pot = table.pot() + legal.callAmount();
        int size = (int) Math.round(pot * fraction);
        int to = legal.canBet() ? size : table.currentBet() + size;
        return legal.canBet() ? betTo(legal, to) : raiseTo(legal, to);
    }

    private static Decision betTo(LegalActions legal, int to) {
        return new Decision(ActionType.BET, clamp(legal, to));
    }

    private static Decision raiseTo(LegalActions legal, int to) {
        return new Decision(ActionType.RAISE, clamp(legal, to));
    }

    /** Clamps to the legal range and rounds to multiples of 5. */
    private static int clamp(LegalActions legal, int amount) {
        int a = Math.max(legal.minTo(), Math.min(legal.maxTo(), amount));
        if (a == legal.minTo() || a == legal.maxTo()) {
            return a;
        }
        int rounded = Math.round(a / 5f) * 5;
        return Math.max(legal.minTo(), Math.min(legal.maxTo(), rounded));
    }
}
