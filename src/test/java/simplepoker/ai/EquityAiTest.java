package simplepoker.ai;

import static simplepoker.Cards.cards;

import java.util.List;
import java.util.Random;
import simplepoker.Check;

public final class EquityAiTest {
    private EquityAiTest() {
    }

    public static void run() {
        Check.group("EquityCalculator");
        Random r = new Random(3);
        double aces = EquityCalculator.equity(cards("As Ah"), List.of(), r, 4000);
        double weak = EquityCalculator.equity(cards("7c 2d"), List.of(), r, 4000);
        // Only three board cards: pocket aces are outdrawn less often than in Hold'em (~0.85 there).
        Check.isTrue(aces > 0.9 && aces < 0.99, "pocket aces pre-flop ~0.95 (got " + fmt(aces) + ")");
        Check.isTrue(weak > 0.2 && weak < 0.45, "7-2 offsuit pre-flop is weak (got " + fmt(weak) + ")");
        Check.equal(1.0, EquityCalculator.equity(cards("As Ks"), cards("Qs Js 10s"), r, 0), "royal flush on the flop always wins");
        double air = EquityCalculator.equity(cards("2c 3d"), cards("Ah Kh 9s"), r, 0);
        Check.isTrue(air < 0.15, "no pair, low cards on the flop (got " + fmt(air) + ")");
    }

    private static String fmt(double d) {
        return String.format("%.3f", d);
    }
}
