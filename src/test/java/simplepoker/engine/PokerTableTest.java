package simplepoker.engine;

import static simplepoker.Cards.cards;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import simplepoker.Check;
import simplepoker.ai.BotAi;
import simplepoker.ai.Decision;
import simplepoker.ai.Personality;
import simplepoker.model.Deck;

public final class PokerTableTest {
    private PokerTableTest() {
    }

    public static void run() {
        Check.group("Hold'em table: positions, blinds and deal order");
        positionsAndBlinds();
        Check.group("Hold'em table: four streets to showdown");
        fourStreets();
        Check.group("Hold'em table: raises, minimum raise, short all-in");
        minimumRaise();
        shortAllInDoesNotReopen();
        Check.group("Hold'em table: everyone folds");
        everyoneFolds();
        Check.group("Hold'em table: side pots");
        sidePots();
        Check.group("Hold'em table: split pot with odd chip");
        splitWithOddChip();
        Check.group("Hold'em table: heads-up rules");
        headsUp();
        Check.group("Hold'em table: tokens and players without chips");
        tokens();
        sittingOut();
        Check.group("Hold'em table: illegal actions");
        illegalActions();
        Check.group("Hold'em table: 1,500 hands of four bots (chip conservation)");
        botSimulation();
    }

    static PokerTable table(int... chips) {
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < chips.length; i++) {
            players.add(new Player("P" + i, i == 0, chips[i]));
        }
        return new PokerTable(players, new Random(1));
    }

    private static Player p(PokerTable t, int seat) {
        return t.players().get(seat);
    }

    private static int chips(PokerTable t) {
        int sum = t.pot();
        for (Player p : t.players()) {
            sum += p.chips();
        }
        return sum;
    }

    /** Everyone left checks or calls until the hand is over. */
    static void checkDown(PokerTable t) {
        int guard = 0;
        while (t.stage().isBetting() && guard++ < 200) {
            if (t.isAwaitingDeal()) {
                t.dealNext();
            } else {
                t.act(t.legalActions().canCheck() ? ActionType.CHECK : ActionType.CALL, 0);
            }
        }
    }

    private static void positionsAndBlinds() {
        PokerTable t = table(1000, 1000, 1000, 1000);
        t.startHand();
        Check.equal(p(t, 0), t.buttonPlayer(), "seat 0 has the button on hand 1");
        Check.equal(990, p(t, 1).chips(), "seat 1 posts the small blind");
        Check.equal(980, p(t, 2).chips(), "seat 2 posts the big blind");
        Check.equal(p(t, 3), t.toAct(), "the player after the big blind acts first");
        Check.equal(30, t.pot(), "pot");
        Check.equal(8, t.dealOrder().size(), "eight hole cards dealt");
        Check.equal(p(t, 1).holeCards().get(0), t.dealOrder().get(0), "dealing starts left of the button");
        Check.equal(p(t, 0).holeCards().get(0), t.dealOrder().get(3), "the button gets the fourth card");
        LegalActions l = t.legalActions();
        Check.isTrue(l.canFold() && l.canCall() && l.canRaise() && !l.canCheck(), "options facing the big blind");
        Check.equal(20, l.callAmount(), "call amount");
        Check.equal(40, l.minTo(), "min raise to");

        t.act(ActionType.FOLD, 0);
        t.act(ActionType.FOLD, 0);
        t.act(ActionType.FOLD, 0);
        t.startHand();
        Check.equal(p(t, 1), t.buttonPlayer(), "button moves clockwise");
        Check.equal(p(t, 0), t.toAct(), "under the gun on hand 2 is seat 0");
    }

    private static void fourStreets() {
        PokerTable t = table(1000, 1000, 1000, 1000);
        t.startHand();
        t.act(ActionType.CALL, 0);
        t.act(ActionType.CALL, 0);
        t.act(ActionType.CALL, 0);
        Check.equal(p(t, 2), t.toAct(), "big blind has the option");
        Check.isTrue(t.legalActions().canCheck() && t.legalActions().canRaise(), "big blind may check or raise");
        t.act(ActionType.CHECK, 0);
        Check.isTrue(t.isAwaitingDeal() && t.toAct() == null, "round closed, waiting for the flop");
        Check.equal(80, t.collectedPot(), "bets collected into the pot");
        Check.isTrue(t.board().isEmpty(), "flop not dealt before dealNext");

        int[] boardSizes = {3, 4, 5};
        Stage[] stages = {Stage.FLOP, Stage.TURN, Stage.RIVER};
        for (int street = 0; street < 3; street++) {
            t.dealNext();
            Check.equal(stages[street], t.stage(), "stage " + stages[street]);
            Check.equal(boardSizes[street], t.board().size(), "board size on the " + stages[street]);
            Check.equal(p(t, 1), t.toAct(), "first player after the button acts first on the " + stages[street]);
            for (int i = 0; i < 4; i++) {
                t.act(ActionType.CHECK, 0);
            }
            Check.isTrue(t.isAwaitingDeal(), "round closed after four checks");
        }
        t.dealNext();
        Check.equal(Stage.HAND_OVER, t.stage(), "showdown after the river");
        Check.equal(4, t.outcome().hands().size(), "four hands shown");
        Check.equal(80, t.outcome().pot(), "pot awarded");
        Check.equal(4000, chips(t), "chips conserved");
    }

    private static void minimumRaise() {
        PokerTable t = table(1000, 1000, 1000, 1000);
        t.startHand();
        t.act(ActionType.RAISE, 60);
        Check.equal(100, t.legalActions().minTo(), "re-raise must add at least the last raise (40)");
        t.act(ActionType.RAISE, 150);
        Check.equal(240, t.legalActions().minTo(), "next minimum is 150 + 90");
    }

    private static void shortAllInDoesNotReopen() {
        PokerTable t = table(1000, 1000, 1000, 70);
        t.startHand();
        t.act(ActionType.CALL, 0);  // seat 3 (50 left)
        t.act(ActionType.CALL, 0);  // seat 0
        t.act(ActionType.CALL, 0);  // seat 1
        t.act(ActionType.CHECK, 0); // seat 2
        t.dealNext();
        t.act(ActionType.BET, 40);  // seat 1
        t.act(ActionType.CALL, 0);  // seat 2
        t.act(ActionType.RAISE, 50); // seat 3 all-in: only 10 more, not a full raise
        Check.isTrue(p(t, 3).isAllIn(), "short stack is all-in");
        Check.equal(p(t, 0), t.toAct(), "seat 0 to act");
        Check.isTrue(t.legalActions().canRaise(), "seat 0 has not acted yet and may raise");
        t.act(ActionType.CALL, 0);
        Check.equal(p(t, 1), t.toAct(), "the bettor must call the extra 10");
        Check.isTrue(!t.legalActions().canRaise() && t.legalActions().canCall(), "but may not re-raise");
        t.act(ActionType.CALL, 0);
        Check.isTrue(!t.legalActions().canRaise(), "same for seat 2");
        t.act(ActionType.CALL, 0);
        Check.isTrue(t.isAwaitingDeal(), "round closed");
    }

    private static void everyoneFolds() {
        PokerTable t = table(1000, 1000, 1000, 1000);
        t.startHand();
        t.act(ActionType.RAISE, 100);
        t.act(ActionType.FOLD, 0);
        t.act(ActionType.FOLD, 0);
        t.act(ActionType.FOLD, 0);
        HandOutcome o = t.outcome();
        Check.isTrue(o.byFold() && o.isWinner(p(t, 3)), "the raiser wins uncontested");
        Check.equal(50, o.pot(), "pot = blinds + matched 20; the uncalled 80 went back");
        Check.equal(1030, p(t, 3).chips(), "winner stack");
        Check.isTrue(o.winningCards().isEmpty() && o.hands().isEmpty(), "nothing shown");
        Check.equal(4000, chips(t), "chips conserved");
    }

    private static void sidePots() {
        PokerTable t = table(1000, 100, 300, 1000);
        // deal: seats 1,2,3,0,1,2,3,0, burn, flop, burn, turn, burn, river
        t.setDeckFactory(() -> Deck.stacked(cards("As Ks Qs 7c Ad Kd Qd 2h 3c Ah Kh Qc 5c 9d 6c 4s")));
        t.startHand();
        t.act(ActionType.RAISE, 1000); // seat 3 all-in
        t.act(ActionType.CALL, 0);     // seat 0 all-in
        t.act(ActionType.CALL, 0);     // seat 1 all-in for 100
        t.act(ActionType.CALL, 0);     // seat 2 all-in for 300
        Check.isTrue(t.isAwaitingDeal() && t.toAct() == null, "everyone is all-in, nobody acts");
        checkDown(t);
        HandOutcome o = t.outcome();
        Check.equal(3, o.pots().size(), "main pot and two side pots");
        Check.equal(400, o.pots().get(0).amount(), "main pot 4 x 100");
        Check.equal(600, o.pots().get(1).amount(), "side pot 3 x 200");
        Check.equal(1400, o.pots().get(2).amount(), "side pot 2 x 700");
        Check.equal(400, o.payout(p(t, 1)), "trip aces win the main pot");
        Check.equal(600, o.payout(p(t, 2)), "trip kings win the first side pot");
        Check.equal(1400, o.payout(p(t, 3)), "trip queens win the second side pot");
        Check.equal(0, o.payout(p(t, 0)), "seat 0 wins nothing");
        Check.equal(p(t, 3), o.winners().get(0), "winners sorted by payout");
        Check.equal(2400, chips(t), "chips conserved");
    }

    private static void splitWithOddChip() {
        PokerTable t = table(1000, 5, 1000, 1000);
        t.setDeckFactory(() -> Deck.stacked(cards("Qs 9c 9d Ad 2h 2c 3d Jc 4c 5h 6d 7c 4d 8s 3c Kh")));
        t.startHand();
        Check.isTrue(p(t, 1).isAllIn(), "small blind all-in for 5");
        checkDown(t);
        HandOutcome o = t.outcome();
        Check.equal(65, o.pot(), "pot 5 + 3 x 20");
        Check.isTrue(o.isSplit(), "two nine-high straights split");
        Check.equal(2, o.topPlayers().size(), "two best hands");
        Check.equal(33, o.payout(p(t, 2)), "seat 2 gets 10 + 23 (odd chip: first after the button)");
        Check.equal(32, o.payout(p(t, 3)), "seat 3 gets 10 + 22");
        Check.equal("Straight, Nine High", o.winningHand().name(), "hand name");
        Check.equal(3005, chips(t), "chips conserved");
    }

    private static void headsUp() {
        PokerTable t = table(1000, 1000);
        t.startHand();
        Check.equal(p(t, 0), t.buttonPlayer(), "button");
        Check.equal(990, p(t, 0).chips(), "the button posts the small blind heads-up");
        Check.equal(p(t, 0), t.toAct(), "and acts first pre-flop");
        t.act(ActionType.CALL, 0);
        t.act(ActionType.CHECK, 0);
        t.dealNext();
        Check.equal(p(t, 1), t.toAct(), "the big blind acts first after the flop");
    }

    private static void tokens() {
        PokerTable t = table(1000, 1000, 1000, 1000);
        t.addTokens(p(t, 0), 500);
        Check.equal(1500, p(t, 0).chips(), "tokens added between hands");
        t.startHand();
        t.addTokens(p(t, 0), 100);
        Check.equal(100, p(t, 0).pendingTokens(), "tokens pending during the hand");
        t.act(ActionType.FOLD, 0);
        t.act(ActionType.FOLD, 0);
        t.act(ActionType.FOLD, 0);
        Check.equal(1600, p(t, 0).chips(), "pending tokens added when the hand ends");
    }

    private static void sittingOut() {
        PokerTable t = table(1000, 0, 1000, 1000);
        t.startHand();
        Check.isTrue(p(t, 1).holeCards().isEmpty() && !p(t, 1).isInHand(), "a player without chips is dealt out");
        Check.equal(6, t.dealOrder().size(), "three players dealt in");
        Check.equal(990, p(t, 2).chips(), "the next player with chips posts the small blind");
        Check.equal(980, p(t, 3).chips(), "big blind");
        Check.isTrue(!table(0, 0, 1000).canStartHand(), "no hand with one player");
    }

    private static void illegalActions() {
        PokerTable t = table(1000, 1000, 1000, 1000);
        t.startHand();
        Check.isTrue(throwsIllegal(() -> t.act(ActionType.CHECK, 0)), "cannot check facing the big blind");
        Check.isTrue(throwsIllegal(() -> t.act(ActionType.RAISE, 30)), "raise below minimum rejected");
        Check.isTrue(throwsIllegal(() -> t.act(ActionType.BET, 100)), "cannot bet when there is a bet");
        Check.isTrue(throwsIllegal(t::startHand), "cannot start a hand during a hand");
        Check.isTrue(throwsIllegal(t::dealNext), "cannot deal while the round is open");
    }

    private static boolean throwsIllegal(Runnable r) {
        try {
            r.run();
            return false;
        } catch (IllegalStateException | IllegalArgumentException e) {
            return true;
        }
    }

    private static void botSimulation() {
        Random random = new Random(42);
        List<Player> players = new ArrayList<>();
        Map<Player, BotAi> bots = new HashMap<>();
        Personality[] styles = {Personality.TIGHT, Personality.AGGRESSIVE, Personality.LOOSE, Personality.AGGRESSIVE};
        for (int i = 0; i < 4; i++) {
            Player p = new Player("B" + i, false, PokerTable.STARTING_CHIPS);
            players.add(p);
            bots.put(p, new BotAi(random, styles[i]));
        }
        PokerTable t = new PokerTable(players, random);
        long tokens = 0;
        int showdowns = 0;
        int sidePots = 0;
        int bluffWins = 0;
        boolean conserved = true;
        boolean legalOnly = true;
        for (int hand = 0; hand < 1500; hand++) {
            for (Player p : players) {
                if (p.chips() == 0) {
                    t.addTokens(p, PokerTable.STARTING_CHIPS);
                    tokens += PokerTable.STARTING_CHIPS;
                }
            }
            t.startHand();
            int guard = 0;
            while (t.stage().isBetting() && guard++ < 300) {
                if (t.isAwaitingDeal()) {
                    t.dealNext();
                    continue;
                }
                Player me = t.toAct();
                Decision d = bots.get(me).decide(t, me);
                try {
                    t.act(d.type(), d.amount());
                } catch (RuntimeException e) {
                    legalOnly = false;
                    t.act(t.legalActions().canCheck() ? ActionType.CHECK : ActionType.FOLD, 0);
                }
            }
            HandOutcome o = t.outcome();
            showdowns += o.byFold() ? 0 : 1;
            sidePots += o.pots().size() > 1 ? 1 : 0;
            bluffWins += o.byFold() && o.pot() > 100 ? 1 : 0;
            long sum = 0;
            for (Player p : players) {
                sum += p.chips();
            }
            conserved &= sum == 4L * PokerTable.STARTING_CHIPS + tokens;
        }
        Check.isTrue(legalOnly, "bots only chose legal actions");
        Check.isTrue(conserved, "chips conserved after every hand");
        Check.isTrue(showdowns > 150 && showdowns < 1400, "mix of showdowns and folds (" + showdowns + " showdowns)");
        Check.isTrue(sidePots > 0, "side pots happened (" + sidePots + ")");
        System.out.printf("  %d showdowns, %d with side pots, %d pots over 100 won without showdown, %d tokens re-bought%n",
                showdowns, sidePots, bluffWins, tokens);
    }
}
