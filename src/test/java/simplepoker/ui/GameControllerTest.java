package simplepoker.ui;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import simplepoker.Cards;
import simplepoker.Check;
import simplepoker.ai.EquityAi;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Stage;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/** Drives the controller like the buttons do (no window needed). */
public final class GameControllerTest {
    private GameControllerTest() {
    }

    static GameController controller(long seed, ManualScheduler scheduler) {
        return controller(seed, scheduler, PokerTable.STARTING_CHIPS, PokerTable.STARTING_CHIPS);
    }

    static GameController controller(long seed, ManualScheduler scheduler, int humanChips, int aiChips) {
        Random random = new Random(seed);
        Player you = new Player("Player 1", true, humanChips);
        Player ai = new Player("Player 2", false, aiChips);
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

        Check.group("GameController: new hand / play again");
        playAgain();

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

    private static void playToEnd(GameController c, ManualScheduler s) {
        int guard = 0;
        while (c.table().stage().isBetting() && guard++ < 50) {
            if (c.isHumanTurn()) {
                c.checkOrCall();
            } else {
                s.runAll();
            }
        }
    }

    private static void playAgain() {
        ManualScheduler s = new ManualScheduler();
        GameController c = controller(7, s);
        c.startHand();
        playToEnd(c, s);
        int human = c.human().chips();
        int ai = c.ai().chips();
        Check.equal(Stage.HAND_OVER, c.table().stage(), "first hand over");
        Check.isTrue(c.canDealNextHand() && !c.humanNeedsTokens(), "next hand can be dealt");
        c.startHand();
        Check.equal(2, c.table().handNumber(), "second hand started without restarting");
        Check.isTrue(c.table().stage().isBetting() && c.table().board().isEmpty() && c.table().outcome() == null, "table reset");
        Check.equal(human + ai, c.human().chips() + c.ai().chips() + c.table().pot(), "balances carried over");
        Check.equal(c.ai(), c.table().buttonPlayer(), "button moved");
        Set<Card> dealt = new HashSet<>(c.human().holeCards());
        dealt.addAll(c.ai().holeCards());
        Check.equal(4, dealt.size(), "fresh deck: four distinct hole cards");
        c.startHand();
        Check.equal(2, c.table().handNumber(), "cannot deal again during a hand");

        // computer goes broke -> re-buys automatically
        ManualScheduler s2 = new ManualScheduler();
        GameController c2 = controller(1, s2, 1000, 20);
        c2.table().setDeckFactory(() -> Deck.stacked(Cards.cards("7c As 2d Ad 3h Ah Kc 9s")));
        c2.startHand();
        playToEnd(c2, s2);
        Check.equal(0, c2.ai().chips(), "computer lost its last 20");
        c2.startHand();
        Check.equal(PokerTable.STARTING_CHIPS - PokerTable.SMALL_BLIND, c2.ai().chips(), "computer re-bought 1000 and posted the small blind (button moved)");

        // human goes broke -> must add tokens
        ManualScheduler s3 = new ManualScheduler();
        GameController c3 = controller(1, s3, 10, 1000);
        c3.table().setDeckFactory(() -> Deck.stacked(Cards.cards("As 7c Ad 2d 3h Ah Kc 9s")));
        c3.startHand();
        playToEnd(c3, s3);
        Check.equal(0, c3.human().chips(), "human lost the last 10");
        Check.isTrue(c3.humanNeedsTokens() && !c3.canDealNextHand(), "human must add tokens");
        c3.startHand();
        Check.equal(1, c3.table().handNumber(), "no hand dealt while broke");
        c3.addTokens(500);
        Check.isTrue(c3.canDealNextHand(), "tokens unlock the next hand");
        c3.startHand();
        Check.equal(2, c3.table().handNumber(), "next hand dealt");
        Check.equal(480, c3.human().chips(), "500 tokens minus the big blind (button moved)");
    }
}
