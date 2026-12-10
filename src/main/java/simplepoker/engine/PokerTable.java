package simplepoker.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/**
 * A no-limit Texas Hold'em table for two to nine players.
 *
 * <p>Flow per hand: the button moves, two hole cards each, blinds 10/20 (heads-up the
 * button posts the small blind) → pre-flop → flop (3) → turn (1) → river (1) → showdown.
 * Pre-flop the player after the big blind acts first, afterwards the first player after
 * the button. Full raises reopen the betting; a short all-in raise does not. Uncalled
 * chips go back, all-ins create side pots, and odd chips of a split go to the first
 * winner after the button.
 *
 * <p>The table stops after every betting round ({@link #isAwaitingDeal()}) until
 * {@link #dealNext()} is called, so the user interface can animate each street. Chips are
 * conserved: nothing is created except through {@link #addTokens}.
 */
public final class PokerTable {
    public static final int SMALL_BLIND = 10;
    public static final int BIG_BLIND = 20;
    public static final int STARTING_CHIPS = 1000;
    private static final int LOG_SIZE = 60;

    private final Player[] seats;
    private final Random random;
    private final List<Card> board = new ArrayList<>(5);
    private final List<Card> dealOrder = new ArrayList<>();
    private final List<String> log = new ArrayList<>();

    private Supplier<Deck> deckFactory;
    private Deck deck;
    private Stage stage = Stage.WAITING;
    private int button = -1;
    private int toAct = -1;
    private boolean awaitingDeal;
    private int currentBet;
    private int minRaise;
    private int handNumber;
    private HandOutcome outcome;

    public PokerTable(List<Player> players, Random random) {
        if (players.size() < 2 || players.size() > 9) {
            throw new IllegalArgumentException("2 to 9 players, got " + players.size());
        }
        this.seats = players.toArray(new Player[0]);
        this.random = random;
        this.deckFactory = () -> new Deck(this.random);
    }

    public PokerTable(Player first, Player second, Random random) {
        this(List.of(first, second), random);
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

    public int seatOf(Player player) {
        for (int i = 0; i < seats.length; i++) {
            if (seats[i] == player) {
                return i;
            }
        }
        return -1;
    }

    /** The player whose turn it is, or {@code null} between betting rounds. */
    public Player toAct() {
        return toAct < 0 ? null : seats[toAct];
    }

    /** True after a betting round closed: {@link #dealNext()} deals the next street or goes to showdown. */
    public boolean isAwaitingDeal() {
        return awaitingDeal;
    }

    public Player buttonPlayer() {
        return button < 0 ? null : seats[button];
    }

    public List<Card> board() {
        return Collections.unmodifiableList(board);
    }

    /** Hole cards of this hand in the order they were dealt. */
    public List<Card> dealOrder() {
        return Collections.unmodifiableList(dealOrder);
    }

    public int currentBet() {
        return currentBet;
    }

    public int handNumber() {
        return handNumber;
    }

    /** Everything in the middle, including bets of the current round (0 between hands). */
    public int pot() {
        if (!stage.isBetting()) {
            return 0;
        }
        int pot = 0;
        for (Player p : seats) {
            pot += p.totalCommitted();
        }
        return pot;
    }

    /** The pot without the bets still in front of the players this round. */
    public int collectedPot() {
        int pot = pot();
        if (stage.isBetting()) {
            for (Player p : seats) {
                pot -= p.streetBet();
            }
        }
        return pot;
    }

    /** Players still holding cards in this hand. */
    public List<Player> playersInHand() {
        List<Player> result = new ArrayList<>();
        for (Player p : seats) {
            if (p.isInHand()) {
                result.add(p);
            }
        }
        return result;
    }

    public HandOutcome outcome() {
        return outcome;
    }

    public List<String> log() {
        return Collections.unmodifiableList(log);
    }

    public boolean canStartHand() {
        if (stage.isBetting()) {
            return false;
        }
        int withChips = 0;
        for (Player p : seats) {
            withChips += p.chips() > 0 ? 1 : 0;
        }
        return withChips >= 2;
    }

    public LegalActions legalActions() {
        if (toAct < 0) {
            return LegalActions.NONE;
        }
        Player p = seats[toAct];
        int toCall = currentBet - p.streetBet();
        int maxTo = p.streetBet() + p.chips();
        boolean othersCanRespond = othersCanAct(toAct);
        // a player who already acted may not re-raise after a short all-in raise
        boolean open = !p.hasActed();

        if (toCall <= 0) {
            boolean canBet = currentBet == 0 && p.chips() > 0 && othersCanRespond;
            boolean canRaise = currentBet > 0 && p.chips() > 0 && othersCanRespond && open;
            int minTo = canBet ? Math.min(BIG_BLIND, maxTo) : Math.min(currentBet + minRaise, maxTo);
            return new LegalActions(false, true, false, 0, canBet, canRaise, minTo, maxTo);
        }
        int callAmount = Math.min(toCall, p.chips());
        boolean canRaise = p.chips() > toCall && othersCanRespond && open;
        int minTo = Math.min(currentBet + minRaise, maxTo);
        return new LegalActions(true, false, true, callAmount, false, canRaise, minTo, maxTo);
    }

    // ---- actions ----

    /** Deals a new hand to every player with chips (at least two). */
    public void startHand() {
        if (!canStartHand()) {
            throw new IllegalStateException("Cannot start a hand now");
        }
        handNumber++;
        button = nextWithChips(button);
        board.clear();
        dealOrder.clear();
        outcome = null;
        awaitingDeal = false;
        for (Player p : seats) {
            p.startHand();
        }
        log("--- Hand #" + handNumber + " ---");

        int players = 0;
        for (Player p : seats) {
            players += p.chips() > 0 ? 1 : 0;
        }
        deck = deckFactory.get();
        for (int round = 0; round < 2; round++) {
            int seat = button;
            for (int k = 0; k < players; k++) {
                seat = nextWithChips(seat);
                Card card = deck.deal();
                seats[seat].receive(card);
                dealOrder.add(card);
            }
        }

        int sbSeat = players == 2 ? button : nextWithChips(button);
        int bbSeat = nextWithChips(sbSeat);
        Player sb = seats[sbSeat];
        Player bb = seats[bbSeat];
        int sbPaid = sb.commit(SMALL_BLIND);
        int bbPaid = bb.commit(BIG_BLIND);
        sb.setLastAction("SB " + sbPaid);
        bb.setLastAction("BB " + bbPaid);
        log(sb.name() + " posts small blind " + sbPaid + (sb.chips() == 0 ? " (all-in)" : ""));
        log(bb.name() + " posts big blind " + bbPaid + (bb.chips() == 0 ? " (all-in)" : ""));

        currentBet = Math.max(sbPaid, bbPaid);
        minRaise = BIG_BLIND;
        stage = Stage.PREFLOP;
        toAct = findToAct(players == 2 ? sbSeat : nextWithChips(bbSeat));
        if (toAct < 0) {
            endRound();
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
                if (playersInHand().size() == 1) {
                    finishUncontested();
                    return;
                }
            }
            case CHECK -> {
                require(legal.canCheck(), "check");
                p.setLastAction("CHECK");
                log(p.name() + " checks");
            }
            case CALL -> {
                require(legal.canCall(), "call");
                p.commit(legal.callAmount());
                boolean allIn = p.chips() == 0;
                p.setLastAction(allIn ? "ALL-IN " + p.streetBet() : "CALL " + legal.callAmount());
                log(p.name() + " calls " + legal.callAmount() + (allIn ? " (all-in)" : ""));
            }
            case BET, RAISE -> {
                require(type == ActionType.BET ? legal.canBet() : legal.canRaise(), type.name().toLowerCase());
                if (amount < legal.minTo() || amount > legal.maxTo()) {
                    throw new IllegalArgumentException(type + " to " + amount + " outside " + legal.minTo() + ".." + legal.maxTo());
                }
                p.commit(amount - p.streetBet());
                int raiseSize = amount - currentBet;
                if (raiseSize >= minRaise) {
                    // a full raise: everybody else may act (and raise) again
                    minRaise = raiseSize;
                    for (Player other : seats) {
                        if (other != p) {
                            other.setActed(false);
                        }
                    }
                }
                currentBet = Math.max(currentBet, amount);
                boolean allIn = p.chips() == 0;
                String verb = type == ActionType.BET ? "BET " : "RAISE ";
                p.setLastAction(allIn ? "ALL-IN " + amount : verb + amount);
                log(p.name() + (type == ActionType.BET ? " bets " : " raises to ") + amount + (allIn ? " (all-in)" : ""));
            }
            default -> throw new IllegalArgumentException(String.valueOf(type));
        }
        p.setActed(true);

        int next = findToAct(toAct + 1);
        if (next < 0) {
            endRound();
        } else {
            toAct = next;
        }
    }

    /** Deals the next street after a closed betting round, or settles the showdown after the river. */
    public void dealNext() {
        if (!awaitingDeal) {
            throw new IllegalStateException("Betting round still open");
        }
        if (stage == Stage.RIVER) {
            showdown();
            return;
        }
        deck.deal(); // burn
        int cards = stage == Stage.PREFLOP ? 3 : 1;
        for (int i = 0; i < cards; i++) {
            board.add(deck.deal());
        }
        stage = Stage.values()[stage.ordinal() + 1];
        if (stage == Stage.FLOP) {
            log("Flop: " + board.stream().map(Card::shortName).collect(Collectors.joining(" ")));
        } else {
            log(stage.displayName() + ": " + board.get(board.size() - 1).shortName());
        }
        for (Player p : seats) {
            if (p.isInHand() && !p.isAllIn()) {
                p.setLastAction("");
            }
        }
        toAct = findToAct(button + 1);
        awaitingDeal = toAct < 0;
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

    /** Adds a line to the table log (e.g. "time is up"). */
    public void note(String line) {
        log(line);
    }

    // ---- internals ----

    private int nextWithChips(int seat) {
        for (int k = 1; k <= seats.length; k++) {
            int s = Math.floorMod(seat + k, seats.length);
            if (seats[s].chips() > 0) {
                return s;
            }
        }
        throw new IllegalStateException("Nobody has chips");
    }

    private boolean othersCanAct(int seat) {
        for (int i = 0; i < seats.length; i++) {
            if (i != seat && seats[i].isInHand() && !seats[i].isAllIn()) {
                return true;
            }
        }
        return false;
    }

    private boolean needsToAct(int seat) {
        Player p = seats[seat];
        if (!p.isInHand() || p.isAllIn()) {
            return false;
        }
        if (p.streetBet() < currentBet) {
            return true;
        }
        return !p.hasActed() && othersCanAct(seat);
    }

    /** First seat from {@code from} (inclusive, clockwise) that has to act, or -1. */
    private int findToAct(int from) {
        for (int k = 0; k < seats.length; k++) {
            int s = Math.floorMod(from + k, seats.length);
            if (needsToAct(s)) {
                return s;
            }
        }
        return -1;
    }

    private void endRound() {
        toAct = -1;
        returnUncalledBet();
        for (Player p : seats) {
            p.newStreet();
        }
        currentBet = 0;
        minRaise = BIG_BLIND;
        awaitingDeal = true;
    }

    /** Gives back the part of the biggest bet that nobody matched. */
    private void returnUncalledBet() {
        Player top = null;
        int max = 0;
        int second = 0;
        for (Player p : seats) {
            int b = p.streetBet();
            if (b > max) {
                second = max;
                max = b;
                top = p;
            } else if (b > second) {
                second = b;
            }
        }
        if (top != null && max > second) {
            top.refund(max - second);
            log("Uncalled " + (max - second) + " returned to " + top.name());
        }
    }

    private void showdown() {
        toAct = -1;
        awaitingDeal = false;
        Map<Player, HandResult> hands = new LinkedHashMap<>();
        for (Player p : seats) {
            if (p.isInHand()) {
                hands.put(p, Showdown.handOf(p.holeCards(), board));
            }
        }
        for (Map.Entry<Player, HandResult> e : hands.entrySet()) {
            log(e.getKey().name() + " shows " + e.getValue().name() + " (" + e.getValue().combinationText() + ")");
        }

        List<HandOutcome.Pot> pots = new ArrayList<>();
        Map<Player, Integer> payouts = new HashMap<>();
        int total = 0;
        List<int[]> rawPots = buildPots();
        for (int[] raw : rawPots) {
            int amount = raw[0];
            List<Player> eligible = new ArrayList<>();
            for (int i = 1; i < raw.length; i++) {
                eligible.add(seats[raw[i]]);
            }
            int best = eligible.stream().mapToInt(p -> hands.get(p).score()).max().orElseThrow();
            List<Player> winners = new ArrayList<>();
            // clockwise from the seat after the button, so odd chips go to the first winner
            for (int k = 1; k <= seats.length; k++) {
                Player p = seats[Math.floorMod(button + k, seats.length)];
                if (eligible.contains(p) && hands.get(p).score() == best) {
                    winners.add(p);
                }
            }
            int share = amount / winners.size();
            int odd = amount % winners.size();
            for (int i = 0; i < winners.size(); i++) {
                payouts.merge(winners.get(i), share + (i < odd ? 1 : 0), Integer::sum);
            }
            pots.add(new HandOutcome.Pot(amount, eligible, winners));
            total += amount;
        }
        payouts.forEach(Player::win);

        List<Player> winners = new ArrayList<>(payouts.keySet());
        winners.sort((a, b) -> payouts.get(b) - payouts.get(a));
        stage = Stage.HAND_OVER;
        outcome = new HandOutcome(winners, hands, total, payouts, false, pots);

        for (int i = 0; i < pots.size(); i++) {
            HandOutcome.Pot pot = pots.get(i);
            String which = pots.size() == 1 ? "" : i == 0 ? " (main pot)" : " (side pot)";
            if (pot.winners().size() == 1) {
                Player w = pot.winners().get(0);
                String kicker = pots.size() == 1
                        ? outcome.kickerOf(w).map(k -> " - " + HandResult.word(k.rank()) + " kicker").orElse("")
                        : "";
                log(w.name() + " wins " + pot.amount() + which + kicker);
            } else {
                log("Split" + which + ": " + pot.winners().stream().map(Player::name).collect(Collectors.joining(", "))
                        + " share " + pot.amount());
            }
        }
        applyPendingTokens();
    }

    /**
     * Splits the committed chips into a main pot and side pots. Each entry is
     * {amount, eligible seats...}; chips of folded players go into the pots they reached.
     */
    private List<int[]> buildPots() {
        int[] rem = new int[seats.length];
        for (int i = 0; i < seats.length; i++) {
            rem[i] = seats[i].totalCommitted();
        }
        List<int[]> pots = new ArrayList<>();
        while (true) {
            int level = Integer.MAX_VALUE;
            for (int i = 0; i < seats.length; i++) {
                if (seats[i].isInHand() && rem[i] > 0) {
                    level = Math.min(level, rem[i]);
                }
            }
            if (level == Integer.MAX_VALUE) {
                break;
            }
            int amount = 0;
            List<Integer> eligible = new ArrayList<>();
            for (int i = 0; i < seats.length; i++) {
                if (seats[i].isInHand() && rem[i] > 0) {
                    eligible.add(i);
                }
                int c = Math.min(rem[i], level);
                amount += c;
                rem[i] -= c;
            }
            int[] pot = new int[eligible.size() + 1];
            pot[0] = amount;
            for (int i = 0; i < eligible.size(); i++) {
                pot[i + 1] = eligible.get(i);
            }
            pots.add(pot);
        }
        int leftover = 0;
        for (int r : rem) {
            leftover += r;
        }
        if (pots.isEmpty()) {
            List<Player> live = playersInHand();
            int[] pot = new int[live.size() + 1];
            for (int i = 0; i < live.size(); i++) {
                pot[i + 1] = seatOf(live.get(i));
            }
            pots.add(pot);
        }
        pots.get(pots.size() - 1)[0] += leftover; // folded chips above every live stack
        return pots;
    }

    private void finishUncontested() {
        toAct = -1;
        awaitingDeal = false;
        returnUncalledBet();
        Player winner = playersInHand().get(0);
        int pot = 0;
        for (Player p : seats) {
            pot += p.totalCommitted();
        }
        winner.win(pot);
        stage = Stage.HAND_OVER;
        outcome = new HandOutcome(List.of(winner), Map.of(), pot, Map.of(winner, pot), true,
                List.of(new HandOutcome.Pot(pot, List.of(winner), List.of(winner))));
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
