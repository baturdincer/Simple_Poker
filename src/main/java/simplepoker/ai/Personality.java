package simplepoker.ai;

/**
 * How a computer player likes to play.
 *
 * @param style      short label shown on the name plate
 * @param looseness  0 = plays only good hands, higher = calls and bets with weaker hands
 * @param aggression 0..1, how often it bets and raises instead of checking and calling
 * @param bluffRate  base chance to bet or raise with a weak hand
 */
public record Personality(String style, double looseness, double aggression, double bluffRate) {
    public static final Personality TIGHT = new Personality("Tight", 0.0, 0.45, 0.05);
    public static final Personality AGGRESSIVE = new Personality("Aggressive", 0.15, 0.85, 0.13);
    public static final Personality LOOSE = new Personality("Loose", 0.35, 0.5, 0.09);
}
