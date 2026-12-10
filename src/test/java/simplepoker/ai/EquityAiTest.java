package simplepoker.ai;

import static simplepoker.Cards.cards;

import java.util.List;
import java.util.Random;
import simplepoker.Check;

public final class EquityAiTest {
    private EquityAiTest() {
    }

    public static void run() {
        Check.group("EquityCalculator (Texas Hold'em)");
        Random r = new Random(3);
        double aces = EquityCalculator.equity(cards("As Ah"), List.of(), 1, r, 6000);
        double weak = EquityCalculator.equity(cards("7c 2d"), List.of(), 1, r, 6000);
        double acesFourWay = EquityCalculator.equity(cards("As Ah"), List.of(), 3, r, 6000);
        Check.isTrue(aces > 0.82 && aces < 0.88, "pocket aces vs one hand ~0.85 (got " + fmt(aces) + ")");
        Check.isTrue(weak > 0.29 && weak < 0.38, "7-2 offsuit vs one hand ~0.35 (got " + fmt(weak) + ")");
        Check.isTrue(acesFourWay > 0.60 && acesFourWay < 0.69, "pocket aces vs three hands ~0.64 (got " + fmt(acesFourWay) + ")");
        Check.equal(1.0, EquityCalculator.equity(cards("As Ks"), cards("Qs Js 10s"), 3, r, 500), "royal flush always wins");
        Check.equal(0.5, EquityCalculator.equity(cards("2c 3d"), cards("Ah Kh Qh Jh 10h"), 1, r, 500),
                "royal flush on the board: always a tie, counted as half a win");
    }

    private static String fmt(double d) {
        return String.format("%.3f", d);
    }
}
