package simplepoker.engine;

import static simplepoker.Cards.cards;

import java.util.List;
import java.util.Random;
import simplepoker.Check;
import simplepoker.ai.Decision;
import simplepoker.ai.EquityAi;
import simplepoker.eval.HandCategory;
import simplepoker.model.Deck;

public final class PokerTableTest {
    private PokerTableTest() {
    }

    public static void run() {
        Check.group("PokerTable: blinds and first action");
        blindsAndLegalActions();
        Check.group("PokerTable: limp, check down to showdown");
        checkDown();
        Check.group("PokerTable: raises and minimum raise");
        minimumRaise();
        Check.group("PokerTable: fold");
        foldAwardsPot();
        Check.group("PokerTable: all-in, uncalled bet returned");
        allInRefund();
        Check.group("PokerTable: split pot");
        splitPot();
        Check.group("PokerTable: short stacks");
        shortBlindAllIn();
        Check.group("PokerTable: tokens");
        tokens();
        Check.group("PokerTable: illegal actions");
        illegalActions();
        Check.group("PokerTable: 3,000 AI vs AI hands (chip conservation)");
        aiSimulation();
    }

    private static PokerTable table(int chips0, int chips1) {
        return new PokerTable(new Player("P1", true, chips0), new Player("P2", false, chips1), new Random(1));
    }

    private static Player p(PokerTable t, int seat) {
        return t.players().get(seat);
    }

    private static int totalChips(PokerTable t) {
        return p(t, 0).chips() + p(t, 1).chips() + t.pot();
    }

    private static void blindsAndLegalActions() {
        PokerTable t = table(1000, 1000);
        t.startHand();
        Check.equal(Stage.PREFLOP, t.stage(), "stage");
        Check.equal(p(t, 0), t.buttonPlayer(), "seat 0 has the button on hand 1");
        Check.equal(990, p(t, 0).chips(), "button posts small blind");
        Check.equal(980, p(t, 1).chips(), "other posts big blind");
        Check.equal(30, t.pot(), "pot");
        Check.equal(p(t, 0), t.toAct(), "small blind acts first pre-flop");
        LegalActions l = t.legalActions();
        Check.isTrue(l.canFold() && l.canCall() && l.canRaise() && !l.canCheck() && !l.canBet(), "options facing the big blind");
        Check.equal(10, l.callAmount(), "call amount");
        Check.equal(40, l.minTo(), "min raise to");
        Check.equal(1000, l.maxTo(), "max raise to");
        Check.equal(2, p(t, 0).holeCards().size(), "two hole cards");
    }

    private static void checkDown() {
        PokerTable t = table(1000, 1000);
        t.startHand();
        t.act(ActionType.CALL, 0);
        Check.equal(p(t, 1), t.toAct(), "big blind gets the option");
        LegalActions l = t.legalActions();
        Check.isTrue(l.canCheck() && l.canRaise() && !l.canFold(), "big blind can check or raise");
        t.act(ActionType.CHECK, 0);
        Check.equal(Stage.FLOP, t.stage(), "flop dealt");
        Check.equal(3, t.board().size(), "three board cards");
        Check.equal(p(t, 1), t.toAct(), "big blind acts first on the flop");
        Check.isTrue(t.legalActions().canBet(), "can bet on an unopened flop");
        t.act(ActionType.CHECK, 0);
        t.act(ActionType.CHECK, 0);
        Check.equal(Stage.HAND_OVER, t.stage(), "showdown after two checks");
        HandOutcome o = t.outcome();
        Check.isTrue(!o.byFold() && o.hands().size() == 2, "showdown outcome");
        Check.equal(40, o.pot(), "pot awarded");
        Check.equal(2000, p(t, 0).chips() + p(t, 1).chips(), "chips conserved");
    }

    private static void minimumRaise() {
        PokerTable t = table(1000, 1000);
        t.startHand();
        t.act(ActionType.RAISE, 60);
        Check.equal(100, t.legalActions().minTo(), "re-raise must add at least the last raise (40)");
        t.act(ActionType.RAISE, 150);
        Check.equal(240, t.legalActions().minTo(), "next minimum is 150 + 90");
        t.act(ActionType.CALL, 0);
        Check.equal(Stage.FLOP, t.stage(), "call closes the round");
        Check.equal(300, t.pot(), "pot after pre-flop");
        t.act(ActionType.BET, 20);
        Check.equal(40, t.legalActions().minTo(), "min raise over a 20 bet");
    }

    private static void foldAwardsPot() {
        PokerTable t = table(1000, 1000);
        t.startHand();
        t.act(ActionType.RAISE, 60);
        t.act(ActionType.FOLD, 0);
        HandOutcome o = t.outcome();
        Check.isTrue(o.byFold() && o.isWinner(p(t, 0)), "raiser wins when the other folds");
        Check.equal(80, o.pot(), "pot");
        Check.equal(1020, p(t, 0).chips(), "winner stack");
        Check.equal(980, p(t, 1).chips(), "folder stack");
        Check.isTrue(o.winningCards().isEmpty(), "no highlighted cards after a fold");
    }

    private static void allInRefund() {
        PokerTable t = table(1000, 300);
        t.startHand();
        t.act(ActionType.RAISE, 1000);
        Check.isTrue(!t.legalActions().canRaise(), "cannot raise an all-in player");
        Check.equal(280, t.legalActions().callAmount(), "call capped by stack");
        t.act(ActionType.CALL, 0);
        Check.equal(Stage.HAND_OVER, t.stage(), "board runs out with both all-in");
        Check.equal(3, t.board().size(), "board dealt");
        Check.equal(600, t.outcome().pot(), "pot is 300 + 300, the uncalled 700 went back");
        Check.equal(1300, p(t, 0).chips() + p(t, 1).chips(), "chips conserved");
    }

    private static void splitPot() {
        PokerTable t = table(1000, 1000);
        // deal order: seat1, seat0, seat1, seat0, burn, flop x3
        t.setDeckFactory(() -> Deck.stacked(cards("2h 2c 3s 3d 9c Ah Kd Qc")));
        t.startHand();
        t.act(ActionType.CALL, 0);
        t.act(ActionType.CHECK, 0);
        t.act(ActionType.CHECK, 0);
        t.act(ActionType.CHECK, 0);
        HandOutcome o = t.outcome();
        Check.isTrue(o.isSplit(), "identical hands split");
        Check.equal(HandCategory.HIGH_CARD, o.winningHand().category(), "both play A-K-Q-3-2");
        Check.equal(1000, p(t, 0).chips(), "seat 0 back to 1000");
        Check.equal(1000, p(t, 1).chips(), "seat 1 back to 1000");
    }

    private static void shortBlindAllIn() {
        PokerTable t = table(5, 1000);
        t.startHand();
        Check.equal(Stage.HAND_OVER, t.stage(), "no decisions left when the small blind is all-in for 5");
        Check.equal(10, t.outcome().pot(), "big blind's extra 15 is returned");
        Check.equal(1005, p(t, 0).chips() + p(t, 1).chips(), "chips conserved");
        Check.isTrue(!table(0, 1000).canStartHand(), "no hand without chips");
    }

    private static void tokens() {
        PokerTable t = table(1000, 1000);
        t.addTokens(p(t, 0), 500);
        Check.equal(1500, p(t, 0).chips(), "tokens added between hands");
        t.startHand();
        t.addTokens(p(t, 0), 100);
        Check.equal(1490, p(t, 0).chips(), "stack unchanged during the hand");
        Check.equal(100, p(t, 0).pendingTokens(), "tokens pending");
        t.act(ActionType.FOLD, 0);
        Check.equal(1590, p(t, 0).chips(), "pending tokens added when the hand ends");
        Check.equal(0, p(t, 0).pendingTokens(), "nothing pending");
    }

    private static void illegalActions() {
        PokerTable t = table(1000, 1000);
        t.startHand();
        Check.isTrue(throwsIllegal(() -> t.act(ActionType.CHECK, 0)), "cannot check facing the big blind");
        Check.isTrue(throwsIllegal(() -> t.act(ActionType.RAISE, 30)), "raise below minimum rejected");
        Check.isTrue(throwsIllegal(() -> t.act(ActionType.BET, 100)), "cannot bet when there is a bet");
        Check.isTrue(throwsIllegal(t::startHand), "cannot start a hand during a hand");
    }

    private static boolean throwsIllegal(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalStateException | IllegalArgumentException e) {
            return true;
        }
    }

    private static void aiSimulation() {
        Random random = new Random(42);
        Player a = new Player("A", false, PokerTable.STARTING_CHIPS);
        Player b = new Player("B", false, PokerTable.STARTING_CHIPS);
        PokerTable t = new PokerTable(a, b, random);
        EquityAi ai = new EquityAi(random);
        long tokens = 0;
        int showdowns = 0;
        int maxActions = 0;
        boolean conserved = true;
        boolean legalOnly = true;
        for (int hand = 0; hand < 3000; hand++) {
            for (Player p : List.of(a, b)) {
                if (p.chips() == 0) {
                    t.addTokens(p, PokerTable.STARTING_CHIPS);
                    tokens += PokerTable.STARTING_CHIPS;
                }
            }
            t.startHand();
            int actions = 0;
            while (t.stage().isBetting()) {
                Player me = t.toAct();
                Decision d = ai.decide(t, me);
                try {
                    t.act(d.type(), d.amount());
                } catch (RuntimeException e) {
                    legalOnly = false;
                    t.act(t.legalActions().canCheck() ? ActionType.CHECK : ActionType.FOLD, 0);
                }
                actions++;
            }
            maxActions = Math.max(maxActions, actions);
            showdowns += t.outcome().byFold() ? 0 : 1;
            conserved &= a.chips() + b.chips() == 2 * PokerTable.STARTING_CHIPS + tokens;
        }
        Check.isTrue(legalOnly, "AI only chose legal actions");
        Check.isTrue(conserved, "chips conserved after every hand");
        Check.isTrue(maxActions < 40, "every hand finished (max " + maxActions + " actions)");
        Check.isTrue(showdowns > 300 && showdowns < 2900, "mix of showdowns and folds (" + showdowns + " showdowns)");
        System.out.printf("  %d showdowns, max %d actions per hand, %d tokens re-bought%n", showdowns, maxActions, tokens);
    }
}
