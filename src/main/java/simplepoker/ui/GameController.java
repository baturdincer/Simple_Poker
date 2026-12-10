package simplepoker.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.LongSupplier;
import simplepoker.ai.AiStrategy;
import simplepoker.ai.Decision;
import simplepoker.engine.ActionType;
import simplepoker.engine.LegalActions;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Stage;
import simplepoker.model.Card;

/**
 * Runs the table in real time for the Swing views (all methods on the event thread).
 *
 * <ul>
 *   <li>Deals with an animation timeline: hole cards fly out one by one, each street's
 *       cards flip over in turn, and at showdown the remaining hands are turned up before
 *       the result (and the winner's chips) is shown.</li>
 *   <li>Every turn has a {@value #TURN_LIMIT_MS} ms limit. Computer players decide after
 *       a random 0-10 s; if you run out of time you check, or fold when you cannot check.</li>
 * </ul>
 *
 * <p>Time comes from an injected clock and {@link Scheduler}, so tests run on virtual time.
 */
public final class GameController {
    public static final int TURN_LIMIT_MS = 10_000;
    public static final int DEAL_STEP_MS = 130;
    public static final int DEAL_FLY_MS = 260;
    public static final int FLIP_MS = 420;
    public static final int REVEAL_STAGGER_MS = 280;
    public static final int STREET_PAUSE_MS = 650;
    public static final int RESULT_DELAY_MS = 250;
    public static final int FLASH_MS = 1500;

    private final PokerTable table;
    private final Player human;
    private final Map<Player, AiStrategy> bots;
    private final Scheduler scheduler;
    private final LongSupplier clock;
    private final Random random;
    private final List<Runnable> listeners = new ArrayList<>();

    private final Map<Card, Long> dealStart = new HashMap<>();
    private final Map<Card, Long> flipStart = new HashMap<>();
    private int handToken;
    private int turnToken;
    private Player turnPlayer;
    private long turnStart;
    private long resultVisibleAt = Long.MAX_VALUE;
    private int visibleLogLimit = -1;
    private String flash;
    private long flashUntil;
    private int amount;

    public GameController(PokerTable table, Player human, Map<Player, AiStrategy> bots, Scheduler scheduler,
                          LongSupplier clock, Random random) {
        this.table = table;
        this.human = human;
        this.bots = Map.copyOf(bots);
        this.scheduler = scheduler;
        this.clock = clock;
        this.random = random;
    }

    // ---- queries ----

    public PokerTable table() {
        return table;
    }

    public Player human() {
        return human;
    }

    public boolean isBot(Player p) {
        return bots.containsKey(p);
    }

    public AiStrategy strategyOf(Player p) {
        return bots.get(p);
    }

    public long now() {
        return clock.getAsLong();
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    /** The player whose turn timer is running, or {@code null}. */
    public Player turnPlayer() {
        return turnPlayer;
    }

    /** Remaining fraction of the current turn's time limit (0..1), 0 when nobody is on the clock. */
    public double turnFraction() {
        return turnPlayer == null ? 0 : Math.max(0, 1 - (now() - turnStart) / (double) TURN_LIMIT_MS);
    }

    public long turnRemainingMs() {
        return turnPlayer == null ? 0 : Math.max(0, TURN_LIMIT_MS - (now() - turnStart));
    }

    public boolean isHumanTurn() {
        return table.stage().isBetting() && turnPlayer == human && table.toAct() == human;
    }

    /** Legal actions for the human, or none when it is not their turn. */
    public LegalActions humanActions() {
        return isHumanTurn() ? table.legalActions() : LegalActions.NONE;
    }

    /** Hole-card deal animation: -1 not dealt yet, 0..1 flying, 1 arrived. */
    public double dealProgress(Card card) {
        Long start = dealStart.get(card);
        if (start == null || now() < start) {
            return -1;
        }
        return Math.min(1, (now() - start) / (double) DEAL_FLY_MS);
    }

    /** Flip animation: NaN if the card is not being turned up, else (now - start) / FLIP_MS (0..1 flipping). */
    public double flipProgress(Card card) {
        Long start = flipStart.get(card);
        return start == null ? Double.NaN : (now() - start) / (double) FLIP_MS;
    }

    /** True once a finished hand's result may be shown (after the showdown cards are turned up). */
    public boolean isResultVisible() {
        return table.stage() == Stage.HAND_OVER && now() >= resultVisibleAt;
    }

    /** The log, without the showdown lines while the cards are still being turned up. */
    public List<String> visibleLog() {
        List<String> log = table.log();
        if (table.stage() == Stage.HAND_OVER && !isResultVisible() && visibleLogLimit >= 0) {
            return log.subList(0, Math.min(visibleLogLimit, log.size()));
        }
        return log;
    }

    /** Stack to show: winnings appear only once the result is visible. */
    public int displayChips(Player p) {
        if (table.stage() == Stage.HAND_OVER && !isResultVisible() && table.outcome() != null) {
            return p.chips() - table.outcome().payout(p);
        }
        return p.chips();
    }

    /** A short message such as "TIME'S UP!", or {@code null}. */
    public String flash() {
        return now() < flashUntil ? flash : null;
    }

    public boolean canDealNextHand() {
        return !table.stage().isBetting() && human.chips() > 0
                && (table.stage() != Stage.HAND_OVER || isResultVisible());
    }

    /** True when the human has no chips left and must add tokens before the next hand. */
    public boolean humanNeedsTokens() {
        return !table.stage().isBetting() && human.chips() == 0
                && (table.stage() != Stage.HAND_OVER || isResultVisible());
    }

    // ---- hand flow ----

    /**
     * Starts the next hand ("New Hand" / "Play Again"): a fresh shuffled deck, same balances.
     * Computer players re-buy automatically when they are broke.
     */
    public void startHand() {
        if (table.stage().isBetting() || human.chips() == 0) {
            fire();
            return;
        }
        for (Player bot : bots.keySet()) {
            if (bot.chips() == 0) {
                table.addTokens(bot, PokerTable.STARTING_CHIPS);
            }
        }
        if (!table.canStartHand()) {
            fire();
            return;
        }
        table.startHand();
        handToken++;
        turnPlayer = null;
        dealStart.clear();
        flipStart.clear();
        resultVisibleAt = Long.MAX_VALUE;
        visibleLogLimit = -1;

        long t = now();
        List<Card> order = table.dealOrder();
        for (int i = 0; i < order.size(); i++) {
            dealStart.put(order.get(i), t + (long) i * DEAL_STEP_MS);
        }
        long dealEnd = t + (long) (order.size() - 1) * DEAL_STEP_MS + DEAL_FLY_MS;
        List<Card> mine = human.holeCards();
        for (int i = 0; i < mine.size(); i++) {
            flipStart.put(mine.get(i), dealEnd + 80 + (long) i * 140);
        }
        later(dealEnd + 80 + 140 + FLIP_MS - t, this::proceed);
        fire();
    }

    /** Moves the hand forward: next street, showdown or the next player's turn. */
    private void proceed() {
        if (table.stage() == Stage.HAND_OVER) {
            onHandOver();
            return;
        }
        if (table.isAwaitingDeal()) {
            turnPlayer = null;
            revealIfAllIn();
            fire();
            later(STREET_PAUSE_MS, this::dealStreet);
            return;
        }
        startTurn();
    }

    private void dealStreet() {
        int before = table.board().size();
        int logMark = table.log().size();
        table.dealNext();
        if (table.stage() == Stage.HAND_OVER) {
            visibleLogLimit = logMark;
            onHandOver();
            return;
        }
        long t = now();
        List<Card> board = table.board();
        int fresh = board.size() - before;
        for (int i = 0; i < fresh; i++) {
            flipStart.put(board.get(before + i), t + 120 + (long) i * REVEAL_STAGGER_MS);
        }
        fire();
        later(120 + (long) (fresh - 1) * REVEAL_STAGGER_MS + FLIP_MS + 150, this::proceed);
    }

    /** When nobody can bet any more (all-in), the hands are turned up before the run-out. */
    private void revealIfAllIn() {
        List<Player> live = table.playersInHand();
        long canAct = live.stream().filter(p -> !p.isAllIn()).count();
        if (live.size() >= 2 && canAct <= 1) {
            revealHands(live);
        }
    }

    private long revealHands(List<Player> players) {
        long t = now();
        long end = t;
        int k = 0;
        for (Player p : players) {
            for (Card c : p.holeCards()) {
                if (!flipStart.containsKey(c)) {
                    long start = t + (long) k++ * (REVEAL_STAGGER_MS / 2);
                    flipStart.put(c, start);
                    end = Math.max(end, start + FLIP_MS);
                }
            }
        }
        return end;
    }

    private void onHandOver() {
        turnPlayer = null;
        long t = now();
        if (table.outcome().byFold()) {
            resultVisibleAt = t;
        } else {
            long end = revealHands(table.playersInHand());
            resultVisibleAt = end + RESULT_DELAY_MS;
        }
        fire();
        later(resultVisibleAt - t, this::fire);
    }

    private void startTurn() {
        int token = ++turnToken;
        Player p = table.toAct();
        turnPlayer = p;
        turnStart = now();
        if (p == human) {
            LegalActions l = table.legalActions();
            amount = l.canWager() ? l.minTo() : 0;
            later(TURN_LIMIT_MS, () -> timeout(token));
        } else {
            int think = random.nextInt(TURN_LIMIT_MS + 1);
            later(think, () -> botAct(token));
        }
        fire();
    }

    private void botAct(int token) {
        if (token != turnToken || turnPlayer == null || table.toAct() != turnPlayer) {
            return;
        }
        Player p = turnPlayer;
        Decision d = bots.get(p).decide(table, p);
        try {
            table.act(d.type(), d.amount());
        } catch (RuntimeException e) {
            table.act(table.legalActions().canCheck() ? ActionType.CHECK : ActionType.FOLD, 0);
        }
        endTurn();
    }

    private void timeout(int token) {
        if (token != turnToken || !isHumanTurn()) {
            return;
        }
        flash = "TIME'S UP!";
        flashUntil = now() + FLASH_MS;
        table.note(human.name() + " ran out of time");
        table.act(table.legalActions().canCheck() ? ActionType.CHECK : ActionType.FOLD, 0);
        endTurn();
    }

    private void endTurn() {
        turnPlayer = null;
        turnToken++;
        proceed();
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
        endTurn();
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

    /** Sets the bet to {@code fraction} of the pot (a raise of that size over the call). */
    public void setAmountToPotFraction(double fraction) {
        LegalActions l = humanActions();
        int size = (int) Math.round((table.pot() + l.callAmount()) * fraction);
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

    /** Runs {@code task} after {@code delayMs} unless a new hand has started meanwhile. */
    private void later(long delayMs, Runnable task) {
        int hand = handToken;
        scheduler.later((int) Math.max(0, delayMs), () -> {
            if (hand == handToken) {
                task.run();
            }
        });
    }

    private void fire() {
        for (Runnable r : List.copyOf(listeners)) {
            r.run();
        }
    }
}
