package simplepoker.ui;

import java.util.ArrayList;
import java.util.List;
import simplepoker.ai.AiStrategy;
import simplepoker.ai.Decision;
import simplepoker.engine.ActionType;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;

/**
 * Connects the table, the computer opponent and the Swing views. All methods run on the
 * event dispatch thread; the opponent "thinks" for a short delay before it acts.
 */
public final class GameController {
    public static final int AI_DELAY_MS = 800;

    private final PokerTable table;
    private final Player human;
    private final Player ai;
    private final AiStrategy strategy;
    private final Scheduler scheduler;
    private final List<Runnable> listeners = new ArrayList<>();
    private boolean aiThinking;
    private int amount;

    public GameController(PokerTable table, Player human, Player ai, AiStrategy strategy, Scheduler scheduler) {
        this.table = table;
        this.human = human;
        this.ai = ai;
        this.strategy = strategy;
        this.scheduler = scheduler;
    }

    public PokerTable table() {
        return table;
    }

    public Player human() {
        return human;
    }

    public Player ai() {
        return ai;
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    public boolean isAiThinking() {
        return aiThinking;
    }

    public boolean isHumanTurn() {
        return table.stage().isBetting() && table.toAct() == human;
    }

    /** Legal actions for the human, or none when it is not their turn. */
    public LegalActions humanActions() {
        return isHumanTurn() ? table.legalActions() : LegalActions.NONE;
    }

    // ---- hand flow ----

    /**
     * Starts the next hand ("New Hand" / "Play Again"): a fresh shuffled deck, same balances.
     * The computer re-buys automatically when it is broke; a broke human must add tokens first.
     */
    public void startHand() {
        if (table.stage().isBetting()) {
            return;
        }
        if (ai.chips() == 0) {
            table.addTokens(ai, PokerTable.STARTING_CHIPS);
        }
        if (!table.canStartHand()) {
            fire();
            return;
        }
        table.startHand();
        afterChange();
    }

    /** True between hands when the next hand can be dealt. */
    public boolean canDealNextHand() {
        return !table.stage().isBetting() && human.chips() > 0;
    }

    /** True when the human has no chips left and must add tokens before the next hand. */
    public boolean humanNeedsTokens() {
        return !table.stage().isBetting() && human.chips() == 0;
    }

    // ---- human actions ----

    public void fold() {
        humanAct(ActionType.FOLD, 0);
    }

    public void checkOrCall() {
        LegalActions l = humanActions();
        if (l.canCheck()) {
            humanAct(ActionType.CHECK, 0);
        } else if (l.canCall()) {
            humanAct(ActionType.CALL, 0);
        }
    }

    /** Bets or raises to the selected amount. */
    public void betOrRaise() {
        LegalActions l = humanActions();
        if (l.canWager()) {
            humanAct(l.canBet() ? ActionType.BET : ActionType.RAISE, amount);
        }
    }

    /** Puts the whole stack in: a bet/raise if possible, otherwise a (short) call. */
    public void allIn() {
        LegalActions l = humanActions();
        if (l.canWager()) {
            humanAct(l.canBet() ? ActionType.BET : ActionType.RAISE, l.maxTo());
        } else if (l.canCall()) {
            humanAct(ActionType.CALL, 0);
        }
    }

    private void humanAct(ActionType type, int value) {
        if (!isHumanTurn()) {
            return;
        }
        table.act(type, value);
        afterChange();
    }

    // ---- bet amount ----

    public int amount() {
        return amount;
    }

    public void stepAmount(int steps) {
        setAmount(amount + steps * PokerTable.BIG_BLIND);
    }

    public void setAmountToMin() {
        setAmount(humanActions().minTo());
    }

    /** Sets the bet to {@code fraction} of the pot (a raise of that size over the current bet). */
    public void setAmountToPotFraction(double fraction) {
        LegalActions l = humanActions();
        int size = (int) Math.round(table.pot() * fraction);
        setAmount(l.canBet() ? size : table.currentBet() + size);
    }

    public void setAmount(int value) {
        LegalActions l = humanActions();
        amount = l.canWager() ? Math.max(l.minTo(), Math.min(l.maxTo(), value)) : 0;
        fire();
    }

    // ---- tokens ----

    public void addTokens(int tokens) {
        table.addTokens(human, tokens);
        fire();
    }

    // ---- internals ----

    private void afterChange() {
        LegalActions l = humanActions();
        amount = l.canWager() ? l.minTo() : 0;
        if (table.stage().isBetting() && table.toAct() == ai && !aiThinking) {
            aiThinking = true;
            scheduler.later(AI_DELAY_MS, this::aiTurn);
        }
        fire();
    }

    private void aiTurn() {
        aiThinking = false;
        if (!table.stage().isBetting() || table.toAct() != ai) {
            return;
        }
        Decision d = strategy.decide(table, ai);
        table.act(d.type(), d.amount());
        afterChange();
    }

    private void fire() {
        for (Runnable r : List.copyOf(listeners)) {
            r.run();
        }
    }
}
