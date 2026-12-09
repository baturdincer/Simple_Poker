package simplepoker.model;

/** The four suits of a standard deck. */
public enum Suit {
    SPADES('S', '♠', false),
    HEARTS('H', '♥', true),
    DIAMONDS('D', '♦', true),
    CLUBS('C', '♣', false);

    private final char letter;
    private final char symbol;
    private final boolean red;

    Suit(char letter, char symbol, boolean red) {
        this.letter = letter;
        this.symbol = symbol;
        this.red = red;
    }

    /** Letter used in the card image file names (e.g. {@code 12H.png}). */
    public char letter() {
        return letter;
    }

    /** Unicode suit symbol (♠ ♥ ♦ ♣). */
    public char symbol() {
        return symbol;
    }

    public boolean isRed() {
        return red;
    }

    public String displayName() {
        String n = name();
        return n.charAt(0) + n.substring(1).toLowerCase();
    }
}
