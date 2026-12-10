package simplepoker.engine;

/** Where the table is in a hand of Texas Hold'em. */
public enum Stage {
    /** No hand has been dealt yet. */
    WAITING,
    /** Hole cards dealt, blinds posted, first betting round. */
    PREFLOP,
    /** Three board cards. */
    FLOP,
    /** Fourth board card. */
    TURN,
    /** Fifth board card, last betting round. */
    RIVER,
    /** Pot awarded (by showdown or because everyone else folded). */
    HAND_OVER;

    /** True while a hand is in progress (from the deal until the pot is awarded). */
    public boolean isBetting() {
        return this == PREFLOP || this == FLOP || this == TURN || this == RIVER;
    }

    public String displayName() {
        return switch (this) {
            case PREFLOP -> "Pre-flop";
            case FLOP -> "Flop";
            case TURN -> "Turn";
            case RIVER -> "River";
            case HAND_OVER -> "Showdown";
            case WAITING -> "";
        };
    }
}
