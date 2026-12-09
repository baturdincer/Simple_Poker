package simplepoker.ui;

import java.util.Random;
import simplepoker.Check;
import simplepoker.ai.EquityAi;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Stage;

/** Drives the controller like the buttons do (no window needed). */
public final class GameControllerTest {
    private GameControllerTest() {
    }

    static GameController controller(long seed, ManualScheduler scheduler) {
        Random random = new Random(seed);
        Player you = new Player("Player 1", true, PokerTable.STARTING_CHIPS);
        Player ai = new Player("Player 2", false, PokerTable.STARTING_CHIPS);
        PokerTable table = new PokerTable(you, ai, random);
        return new GameController(table, you, ai, new EquityAi(random), scheduler);
    }

    public static void run() {
        Check.group("GameController: betting flow");
        ManualScheduler s = new ManualScheduler();
        GameController c = controller(5, s);
        c.startHand();
        Check.isTrue(c.isHumanTurn(), "human (button) acts first pre-flop");
        Check.equal(40, c.amount(), "bet size starts at the minimum raise");
        c.stepAmount(2);
        Check.equal(80, c.amount(), "+ adds a big blind per step");
        c.stepAmount(-10);
        Check.equal(40, c.amount(), "- stops at the minimum");
        c.setAmountToPotFraction(1.0);
        Check.equal(50, c.amount(), "pot-size raise = current bet 20 + pot 30");
        c.betOrRaise();
        Check.isTrue(!c.isHumanTurn() && s.hasPending(), "computer thinks after the raise");
        c.fold(); // ignored: not the human's turn
        Check.isTrue(c.table().stage().isBetting() && !c.human().hasFolded(), "buttons do nothing on the computer's turn");
        s.runAll();
        Check.isTrue(c.isHumanTurn() || c.table().stage() == Stage.HAND_OVER, "computer answered");

        Check.group("GameController: 200 hands through the controller");
        ManualScheduler s2 = new ManualScheduler();
        GameController c2 = controller(11, s2);
        int hands = 0;
        int showdowns = 0;
        boolean ok = true;
        for (int h = 0; h < 200; h++) {
            if (c2.human().chips() == 0) {
                c2.addTokens(500);
            }
            if (c2.ai().chips() == 0) {
                c2.table().addTokens(c2.ai(), PokerTable.STARTING_CHIPS);
            }
            c2.startHand();
            int guard = 0;
            while (c2.table().stage().isBetting() && guard++ < 50) {
                if (c2.isHumanTurn()) {
                    if (h % 3 == 0 && c2.humanActions().canWager()) {
                        c2.betOrRaise();
                    } else {
                        c2.checkOrCall();
                    }
                } else {
                    s2.runAll();
                }
            }
            ok &= c2.table().stage() == Stage.HAND_OVER;
            hands++;
            showdowns += c2.table().outcome().byFold() ? 0 : 1;
        }
        Check.isTrue(ok, "every hand reached the end");
        Check.equal(200, hands, "hands played");
        Check.isTrue(showdowns > 20, "some hands went to showdown (" + showdowns + ")");
    }
}
