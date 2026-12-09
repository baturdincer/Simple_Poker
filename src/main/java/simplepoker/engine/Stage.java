package simplepoker.engine;

/** Where the table is in a hand. */
public enum Stage {
    /** No hand has been dealt yet. */
    WAITING,
    /** Hole cards dealt, blinds posted, first betting round. */
    PREFLOP,
    /** Three board cards dealt, second betting round. */
    FLOP,
    /** Pot awarded (by showdown or fold). */
    HAND_OVER;

    public boolean isBetting() {
        return this == PREFLOP || this == FLOP;
    }
}
