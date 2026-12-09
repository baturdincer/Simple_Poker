package simplepoker.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import simplepoker.model.Card;

/** A seat at the table: stack, hole cards and this hand's betting state. */
public final class Player {
    private final String name;
    private final boolean human;
    private final List<Card> holeCards = new ArrayList<>(2);
    private int chips;
    private int pendingTokens;
    private int streetBet;
    private int totalCommitted;
    private boolean folded;
    private boolean acted;
    private String lastAction = "";

    public Player(String name, boolean human, int chips) {
        if (chips < 0) {
            throw new IllegalArgumentException("chips < 0");
        }
        this.name = name;
        this.human = human;
        this.chips = chips;
    }

    public String name() {
        return name;
    }

    public boolean isHuman() {
        return human;
    }

    /** Chips behind (not yet put into the pot). */
    public int chips() {
        return chips;
    }

    /** Simulation tokens bought during a hand; they are added when the hand ends. */
    public int pendingTokens() {
        return pendingTokens;
    }

    public List<Card> holeCards() {
        return Collections.unmodifiableList(holeCards);
    }

    /** Chips put in on the current betting round. */
    public int streetBet() {
        return streetBet;
    }

    /** Chips put in during the whole hand. */
    public int totalCommitted() {
        return totalCommitted;
    }

    public boolean hasFolded() {
        return folded;
    }

    public boolean isInHand() {
        return !holeCards.isEmpty() && !folded;
    }

    public boolean isAllIn() {
        return isInHand() && chips == 0;
    }

    /** Short description of the last action this hand, e.g. "RAISE 80". */
    public String lastAction() {
        return lastAction;
    }

    // ---- state changes, driven by PokerTable ----

    void startHand() {
        holeCards.clear();
        streetBet = 0;
        totalCommitted = 0;
        folded = false;
        acted = false;
        lastAction = "";
    }

    void receive(Card card) {
        holeCards.add(card);
    }

    /** Moves up to {@code amount} chips into the pot; returns what was actually put in. */
    int commit(int amount) {
        int paid = Math.min(amount, chips);
        chips -= paid;
        streetBet += paid;
        totalCommitted += paid;
        return paid;
    }

    void refund(int amount) {
        streetBet -= amount;
        totalCommitted -= amount;
        chips += amount;
    }

    void win(int amount) {
        chips += amount;
    }

    void addChips(int amount) {
        chips += amount;
    }

    void queueTokens(int amount) {
        pendingTokens += amount;
    }

    int takePendingTokens() {
        int t = pendingTokens;
        pendingTokens = 0;
        return t;
    }

    void fold() {
        folded = true;
    }

    boolean hasActed() {
        return acted;
    }

    void setActed(boolean acted) {
        this.acted = acted;
    }

    void newStreet() {
        streetBet = 0;
        acted = false;
    }

    void setLastAction(String lastAction) {
        this.lastAction = lastAction;
    }

    @Override
    public String toString() {
        return name + " (" + chips + ")";
    }
}
