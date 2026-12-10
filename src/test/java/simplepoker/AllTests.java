package simplepoker;

import simplepoker.ai.EquityAiTest;
import simplepoker.engine.PokerTableTest;
import simplepoker.eval.HandEvaluatorTest;
import simplepoker.eval.HandNamesTest;
import simplepoker.ui.GameControllerTest;

/** Runs every test; exit code 1 if anything failed. */
public final class AllTests {
    private AllTests() {
    }

    public static void main(String[] args) {
        long start = System.nanoTime();
        HandEvaluatorTest.run();
        HandNamesTest.run();
        PokerTableTest.run();
        EquityAiTest.run();
        GameControllerTest.run();
        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.printf("%n%d passed, %d failed (%d ms)%n", Check.passed(), Check.failed(), ms);
        System.exit(Check.failed() == 0 ? 0 : 1);
    }
}
