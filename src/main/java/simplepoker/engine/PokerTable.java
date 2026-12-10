package simplepoker.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/**
 * Heads-up no-limit table for the SimplePoker variant: each player gets two hole cards,
 * three board cards are dealt after the first betting round, and the best five cards
 * (two hole + three board) win.
 *
 * <p>Flow per hand: blinds → pre-flop betting (button/small blind acts first) → flop →
 * flop betting (big blind acts first) → showdown. Uncalled chips are returned, a split pot
 * gives the odd chip to the player out of position, and tokens bought during a hand are
 * added once it ends. Chips are conserved: nothing is created except through
 * {@link #addTokens}.
 */
public final class PokerTable {
    public static final int SMALL_BLIND = 10;
    public static final int BIG_BLIND = 20;
    public static final int STARTING_CHIPS = 1000;
    private static final int LOG_SIZE = 50;

    private final Player[] seats;
    private final Random random;
    private final List<Card> board = new ArrayList<>(3);
    private final List<String> log = new ArrayList<>();

    private Supplier<Deck> deckFactory;
    private Deck deck;
    private Stage stage = Stage.WAITING;
    private int button = 1; // flips to seat 0 on the first hand
    private int toAct = -1;
    private int currentBet;
    private int minRaise;
    private int handNumber;
    private HandOutcome outcome;

    public PokerTable(Player first, Player second, Random random) {
        this.seats = new Player[] {first, second};
        this.random = random;
        this.deckFactory = () -> new Deck(this.random);
    }

    /** Replaces the shuffled deck, e.g. with {@link Deck#stacked} in tests. */
    public void setDeckFactory(Supplier<Deck> deckFactory) {
        this.deckFactory = deckFactory;
    }

    // ---- queries ----

    public Stage stage() {
        return stage;
    }

    public List<Player> players() {
        return List.of(seats);
    }

    public Player opponentOf(Player player) {
        return seats[0] == player ? seats[1] : seats[0];
    }

    /** The player whose turn it is, or {@code null} outside a betting round. */
    public Player toAct() {
        return toAct < 0 ? null : seats[toAct];
    }

    public Player buttonPlayer() {
        return stage == Stage.WAITING ? null : seats[button];
    }

    public List<Card> board() {
        return Collections.unmodifiableList(board);
    }

    public int currentBet() {
        return currentBet;
    }

    public int handNumber() {
        return handNumber;
    }

    /** Everything in the middle, including bets of the current round. */
    public int pot() {
        if (stage == Stage.HAND_OVER || stage == Stage.WAITING) {
            return 0;
        }
        return seats[0].totalCommitted() + seats[1].totalCommitted();
    }

    /** The pot without the bets still in front of the players this round. */
    public int collectedPot() {
        return pot() - (stage.isBetting() ? seats[0].streetBet() + seats[1].streetBet() : 0);
    }

    public HandOutcome outcome() {
        return outcome;
    }

    public List<String> log() {
        return Collections.unmodifiableList(log);
    }

    public boolean canStartHand() {
        return !stage.isBetting() && seats[0].chips() > 0 && seats[1].chips() > 0;
    }

    public LegalActions legalActions() {
        if (toAct < 0) {
            return LegalActions.NONE;
        }
        Player p = seats[toAct];
        Player opp = seats[1 - toAct];
        int toCall = currentBet - p.streetBet();
        int maxTo = p.streetBet() + p.chips();
        boolean opponentCanRespond = opp.isInHand() && !opp.isAllIn();

        if (toCall <= 0) {
            boolean canBet = currentBet == 0 && p.chips() > 0 && opponentCanRespond;
            boolean canRaise = currentBet > 0 && p.chips() > 0 && opponentCanRespond;
            int minTo = canBet ? Math.min(BIG_BLIND, maxTo) : Math.min(currentBet + minRaise, maxTo);
            return new LegalActions(false, true, false, 0, canBet, canRaise, minTo, maxTo);
        }
        int callAmount = Math.min(toCall, p.chips());
        boolean canRaise = p.chips() > toCall && opponentCanRespond;
        int minTo = Math.min(currentBet + minRaise, maxTo);
        return new LegalActions(true, false, true, callAmount, false, canRaise, minTo, maxTo);
    }

    // ---- actions ----

    /** Deals a new hand. Requires both players to have chips. */
    public void startHand() {
        if (!canStartHand()) {
            throw new IllegalStateException("Cannot start a hand now");
        }
        handNumber++;
        button = 1 - button;
        board.clear();
        outcome = null;
        for (Player p : seats) {
            p.startHand();
        }
        log("--- Hand #" + handNumber + " ---");

        deck = deckFactory.get();
        for (int round = 0; round < 2; round++) {
            seats[1 - button].receive(deck.deal());
            seats[button].receive(deck.deal());
        }

        Player sb = seats[button];
        Player bb = seats[1 - button];
        int sbPaid = sb.commit(SMALL_BLIND);
        int bbPaid = bb.commit(BIG_BLIND);
        sb.setLastAction("SB " + sbPaid);
        bb.setLastAction("BB " + bbPaid);
        log(sb.name() + " posts small blind " + sbPaid + (sb.chips() == 0 ? " (all-in)" : ""));
        log(bb.name() + " posts big blind " + bbPaid + (bb.chips() == 0 ? " (all-in)" : ""));

        currentBet = Math.max(sbPaid, bbPaid);
        minRaise = BIG_BLIND;
        stage = Stage.PREFLOP;
        toAct = firstToAct(button);
        if (toAct < 0) {
            endStreet();
        }
    }

    /**
     * Applies an action for the player to act.
     *
     * @param amount for BET/RAISE the total bet to make on this street; ignored otherwise
     */
    public void act(ActionType type, int amount) {
        if (toAct < 0) {
            throw new IllegalStateException("Nobody is to act");
        }
        Player p = seats[toAct];
        LegalActions legal = legalActions();
        switch (type) {
            case FOLD -> {
                require(legal.canFold(), "fold");
                p.fold();
                p.setLastAction("FOLD");
                log(p.name() + " folds");
                finishByFold(seats[1 - toAct]);
                return;
            }
            case CHECK -> {
                require(legal.canCheck(), "check");
                p.setLastAction("CHECK");
                log(p.name() + " checks");
            }
            case CALL -> {
                require(legal.canCall(), "call");
                p.commit(legal.callAmount());
                String allIn = p.chips() == 0 ? " (all-in)" : "";
                p.setLastAction(p.chips() == 0 ? "ALL-IN " + legal.callAmount() : "CALL " + legal.callAmount());
                log(p.name() + " calls " + legal.callAmount() + allIn);
            }
            case BET, RAISE -> {
                require(type == ActionType.BET ? legal.canBet() : legal.canRaise(), type.name().toLowerCase());
                if (amount < legal.minTo() || amount > legal.maxTo()) {
                    throw new IllegalArgumentException(type + " to " + amount + " outside " + legal.minTo() + ".." + legal.maxTo());
                }
                p.commit(amount - p.streetBet());
                int raiseSize = amount - currentBet;
                if (raiseSize >= minRaise) {
                    minRaise = raiseSize;
                }
                currentBet = Math.max(currentBet, amount);
                seats[1 - toAct].setActed(false);
                boolean allIn = p.chips() == 0;
                String verb = type == ActionType.BET ? "BET " : "RAISE ";
                p.setLastAction(allIn ? "ALL-IN " + amount : verb + amount);
                log(p.name() + (type == ActionType.BET ? " bets " : " raises to ") + amount + (allIn ? " (all-in)" : ""));
            }
            default -> throw new IllegalArgumentException(String.valueOf(type));
        }
        p.setActed(true);

        int next = nextToAct(toAct);
        if (next < 0) {
            endStreet();
        } else {
            toAct = next;
        }
    }

    /**
     * Adds simulation tokens to a player's stack. During a hand the tokens are held back
     * and added when the hand ends, so they never change a betting round in progress.
     */
    public void addTokens(Player player, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        if (stage.isBetting()) {
            player.queueTokens(amount);
            log(player.name() + " buys " + amount + " tokens (added after this hand)");
        } else {
            player.addChips(amount);
            log(player.name() + " adds " + amount + " tokens");
        }
    }

    // ---- internals ----

    private boolean needsToAct(int seat) {
        Player p = seats[seat];
        if (!p.isInHand() || p.isAllIn()) {
            return false;
        }
        if (p.streetBet() < currentBet) {
            return true;
        }
        Player opp = seats[1 - seat];
        return !p.hasActed() && opp.isInHand() && !opp.isAllIn();
    }

    private int firstToAct(int seat) {
        if (needsToAct(seat)) {
            return seat;
        }
        return needsToAct(1 - seat) ? 1 - seat : -1;
    }

    private int nextToAct(int justActed) {
        return firstToAct(1 - justActed);
    }

    private void endStreet() {
        returnUncalledBet();
        if (stage == Stage.PREFLOP) {
            deck.deal(); // burn
            for (int i = 0; i < 3; i++) {
                board.add(deck.deal());
            }
            log("Flop: " + board.stream().map(Card::shortName).collect(Collectors.joining(" ")));
            stage = Stage.FLOP;
            for (Player p : seats) {
                p.newStreet();
            }
            currentBet = 0;
            minRaise = BIG_BLIND;
            toAct = firstToAct(1 - button);
            if (toAct < 0) {
                showdown();
            }
        } else {
            showdown();
        }
    }

    private void returnUncalledBet() {
        int diff = seats[0].streetBet() - seats[1].streetBet();
        if (diff != 0) {
            Player over = diff > 0 ? seats[0] : seats[1];
            over.refund(Math.abs(diff));
            log("Uncalled " + Math.abs(diff) + " returned to " + over.name());
        }
    }

    private void showdown() {
        toAct = -1;
        int pot = seats[0].totalCommitted() + seats[1].totalCommitted();
        Map<Player, HandResult> hands = new HashMap<>();
        for (Player p : seats) {
            hands.put(p, Showdown.handOf(p.holeCards(), board));
        }
        int cmp = hands.get(seats[0]).compareTo(hands.get(seats[1]));
        Map<Player, Integer> payouts = new HashMap<>();
        List<Player> winners;
        if (cmp != 0) {
            Player w = cmp > 0 ? seats[0] : seats[1];
            winners = List.of(w);
            payouts.put(w, pot);
        } else {
            winners = List.of(seats[0], seats[1]);
            Player outOfPosition = seats[1 - button];
            int half = pot / 2;
            payouts.put(seats[button], half);
            payouts.put(outOfPosition, pot - half);
        }
        payouts.forEach(Player::win);
        stage = Stage.HAND_OVER;
        outcome = new HandOutcome(winners, hands, pot, payouts, null);

        for (Player p : seats) {
            HandResult h = hands.get(p);
            log(p.name() + " shows " + h.name() + " (" + h.combinationText() + ")");
        }
        if (winners.size() == 1) {
            Player w = winners.get(0);
            log(w.name() + " wins " + pot + outcome.kickerOf(w).map(k -> " - " + HandResult.word(k.rank()) + " kicker").orElse(""));
        } else {
            log("Split pot: " + payouts.get(seats[0]) + " / " + payouts.get(seats[1]));
        }
        applyPendingTokens();
    }

    private void finishByFold(Player winner) {
        toAct = -1;
        int pot = seats[0].totalCommitted() + seats[1].totalCommitted();
        winner.win(pot);
        stage = Stage.HAND_OVER;
        outcome = new HandOutcome(List.of(winner), Map.of(), pot, Map.of(winner, pot), opponentOf(winner));
        log(winner.name() + " wins " + pot);
        applyPendingTokens();
    }

    private void applyPendingTokens() {
        for (Player p : seats) {
            int t = p.takePendingTokens();
            if (t > 0) {
                p.addChips(t);
                log(p.name() + " receives " + t + " tokens");
            }
        }
    }

    private void log(String line) {
        log.add(line);
        if (log.size() > LOG_SIZE) {
            log.remove(0);
        }
    }

    private static void require(boolean allowed, String what) {
        if (!allowed) {
            throw new IllegalStateException("Cannot " + what + " now");
        }
    }
}
