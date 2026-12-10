package simplepoker.ui;

import static simplepoker.Cards.cards;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import simplepoker.Check;
import simplepoker.ai.AiStrategy;
import simplepoker.ai.BotAi;
import simplepoker.ai.Personality;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.engine.Stage;
import simplepoker.model.Card;
import simplepoker.model.Deck;

/** Drives the controller like the buttons do, on virtual time (no window needed). */
public final class GameControllerTest {
    private GameControllerTest() {
    }

    static GameController controller(long seed, VirtualTime time) {
        return controller(seed, time, 1000, 1000, 1000, 1000);
    }

    /** You (seat 0) and three bots: Rocky (tight), Blaze (aggressive), Lucky (loose). */
    static GameController controller(long seed, VirtualTime time, int you, int rocky, int blaze, int lucky) {
        Random random = new Random(seed);
        Player human = new Player("Player 1", true, you);
        Player r = new Player("Rocky", false, rocky);
        Player b = new Player("Blaze", false, blaze);
        Player l = new Player("Lucky", false, lucky);
        PokerTable table = new PokerTable(List.of(human, r, b, l), random);
        Map<Player, AiStrategy> bots = new LinkedHashMap<>();
        bots.put(r, new BotAi(random, Personality.TIGHT));
        bots.put(b, new BotAi(random, Personality.AGGRESSIVE));
        bots.put(l, new BotAi(random, Personality.LOOSE));
        return new GameController(table, human, bots, time, time::now, random);
    }

    /** Plays until the hand is over; the human checks or calls. Returns false if it got stuck. */
    static boolean playHand(GameController c, VirtualTime time) {
        int guard = 0;
        while (c.table().stage().isBetting() && guard++ < 10_000) {
            if (c.isHumanTurn()) {
                c.checkOrCall();
            } else if (time.hasPending()) {
                time.runNext();
            } else {
                return false;
            }
        }
        return c.table().stage() == Stage.HAND_OVER;
    }

    public static void run() {
        Check.group("GameController: dealing animation and first turn");
        dealing();
        Check.group("GameController: bots think 0-10 s");
        thinkTimes();
        Check.group("GameController: your 10 s time limit");
        humanTimeLimit();
        Check.group("GameController: street reveals and showdown");
        revealsAndShowdown();
        Check.group("GameController: new hand / play again");
        playAgain();
        Check.group("GameController: 150 hands through the controller");
        manyHands();
    }

    private static void dealing() {
        VirtualTime time = new VirtualTime();
        GameController c = controller(5, time);
        c.startHand();
        List<Card> order = c.table().dealOrder();
        Check.equal(0.0, c.dealProgress(order.get(0)), "first card starts flying at once");
        Check.equal(-1.0, c.dealProgress(order.get(7)), "last card not dealt yet");
        Check.isTrue(c.turnPlayer() == null && !c.isHumanTurn(), "nobody is on the clock while dealing");
        Check.isTrue(Double.isNaN(c.flipProgress(c.table().players().get(1).holeCards().get(0))), "bot cards stay face down");
        time.runUntil(() -> c.turnPlayer() != null);
        Check.isTrue(c.dealProgress(order.get(7)) == 1.0, "all cards arrived before the first turn");
        Check.isTrue(c.flipProgress(c.human().holeCards().get(1)) >= 1, "your cards were turned up");
        Check.equal(c.table().players().get(3), c.turnPlayer(), "under the gun (Lucky) is on the clock first");
    }

    private static void thinkTimes() {
        VirtualTime time = new VirtualTime();
        GameController c = controller(8, time);
        long min = Long.MAX_VALUE;
        long max = 0;
        int turns = 0;
        for (int hand = 0; hand < 25; hand++) {
            if (c.human().chips() == 0) {
                c.addTokens(1000);
            }
            c.startHand();
            int guard = 0;
            while (c.table().stage().isBetting() && guard++ < 5000) {
                if (c.isHumanTurn()) {
                    c.checkOrCall();
                    continue;
                }
                Player bot = c.turnPlayer();
                if (bot == null) {
                    time.runNext();
                    continue;
                }
                long start = time.now();
                time.runUntil(() -> c.turnPlayer() != bot);
                long took = time.now() - start;
                min = Math.min(min, took);
                max = Math.max(max, took);
                turns++;
            }
            time.runUntil(() -> false);
        }
        Check.isTrue(turns > 50, "bot turns observed (" + turns + ")");
        Check.isTrue(max <= GameController.TURN_LIMIT_MS, "no bot took longer than 10 s (max " + max + " ms)");
        Check.isTrue(min < 1500 && max > 8000, "think times spread over 0-10 s (" + min + ".." + max + " ms)");
    }

    private static void humanTimeLimit() {
        VirtualTime time = new VirtualTime();
        GameController c = controller(3, time);
        c.startHand();
        time.runUntil(c::isHumanTurn);
        Check.isTrue(c.isHumanTurn(), "your turn came");
        Check.equal(1.0, c.turnFraction(), "timer bar full");
        time.advance(5000);
        Check.isTrue(Math.abs(c.turnFraction() - 0.5) < 1e-9, "half the time left after 5 s");
        Check.equal(5000L, c.turnRemainingMs(), "remaining ms");
        time.advance(4999);
        Check.isTrue(c.isHumanTurn(), "still your turn at 9.999 s");
        time.advance(1);
        Check.isTrue(!c.isHumanTurn(), "time is up at 10 s");
        Check.equal("TIME'S UP!", c.flash(), "flash message");
        String last = c.human().lastAction();
        Check.isTrue(last.equals("FOLD") || last.equals("CHECK"), "auto check or fold (" + last + ")");
        Check.isTrue(c.table().log().stream().anyMatch(l -> l.equals("Player 1 ran out of time")), "logged");

        VirtualTime t2 = new VirtualTime();
        GameController c2 = controller(3, t2);
        c2.startHand();
        t2.runUntil(c2::isHumanTurn);
        Check.equal(c2.table().legalActions().minTo(), c2.amount(), "bet size starts at the minimum");
        c2.stepAmount(2);
        Check.equal(c2.table().legalActions().minTo() + 40, c2.amount(), "+ adds a big blind per step");
        c2.checkOrCall();
        Check.isTrue(!c2.isHumanTurn() && !c2.human().hasFolded(), "acted in time");
        Check.isTrue(c2.table().log().stream().noneMatch(l -> l.contains("ran out of time")), "the old timer did not fire");
    }

    private static void revealsAndShowdown() {
        VirtualTime time = new VirtualTime();
        GameController c = controller(1, time);
        // bots: Rocky Ad Ac, Blaze Kd Kc, Lucky Qs Qc; you 7c 2h; board As Ks Qd, 9h, 4c
        c.table().setDeckFactory(() -> Deck.stacked(cards("Ad Kd Qs 7c Ac Kc Qc 2h 3c As Ks Qd 3d 9h 3h 4c")));
        c.startHand();
        int guard = 0;
        while (c.table().board().isEmpty() && guard++ < 5000 && c.table().stage().isBetting()) {
            if (c.isHumanTurn()) {
                c.checkOrCall();
            } else {
                time.runNext();
            }
        }
        if (c.table().stage() == Stage.FLOP) {
            List<Card> board = c.table().board();
            double f0 = c.flipProgress(board.get(0));
            double f2 = c.flipProgress(board.get(2));
            Check.isTrue(f0 < 0 && f2 < f0, "flop cards flip one after another");
            Check.isTrue(c.turnPlayer() == null, "nobody acts while the flop is turned up");
            time.runUntil(() -> c.turnPlayer() != null || !c.table().stage().isBetting());
            Check.isTrue(c.flipProgress(board.get(2)) >= 1, "flop fully revealed before the next turn");
        }
        Check.isTrue(playHand(c, time), "hand finished");
        if (!c.table().outcome().byFold()) {
            Check.isTrue(!c.isResultVisible(), "result hidden while hands are turned up");
            Player w = c.table().outcome().winners().get(0);
            Check.equal(w.chips() - c.table().outcome().payout(w), c.displayChips(w), "winnings not shown yet");
            Check.isTrue(c.visibleLog().size() < c.table().log().size(), "showdown lines held back");
            time.runUntil(c::isResultVisible);
            Check.isTrue(c.isResultVisible(), "result shown after the reveal");
            Check.equal(w.chips(), c.displayChips(w), "winnings shown");
            for (Player p : c.table().playersInHand()) {
                Check.isTrue(c.flipProgress(p.holeCards().get(1)) >= 1, p.name() + "'s cards are face up");
            }
        }
    }

    private static void playAgain() {
        VirtualTime time = new VirtualTime();
        GameController c = controller(7, time);
        c.startHand();
        while (c.table().stage().isBetting()) {
            if (c.isHumanTurn()) {
                c.fold(); // keep your chips for the next hand
            } else {
                time.runNext();
            }
        }
        int total = c.table().players().stream().mapToInt(Player::chips).sum();
        time.runUntil(c::isResultVisible);
        Check.isTrue(c.canDealNextHand() && !c.humanNeedsTokens(), "next hand can be dealt");
        c.startHand();
        Check.equal(2, c.table().handNumber(), "second hand started without restarting");
        Check.isTrue(c.table().board().isEmpty() && c.table().outcome() == null, "table reset");
        Check.equal(total, c.table().players().stream().mapToInt(Player::chips).sum() + c.table().pot(), "balances carried over");
        Set<Card> dealt = new HashSet<>(c.table().dealOrder());
        Check.equal(8, dealt.size(), "fresh deck: eight distinct hole cards");
        c.startHand();
        Check.equal(2, c.table().handNumber(), "cannot deal again during a hand");

        // a broke bot re-buys automatically
        VirtualTime t2 = new VirtualTime();
        GameController c2 = controller(1, t2, 1000, 0, 1000, 1000);
        c2.startHand();
        Player rocky = c2.table().players().get(1);
        Check.equal(990, rocky.chips(), "Rocky re-bought 1000 and posted the small blind");

        // you go broke -> must add tokens
        VirtualTime t3 = new VirtualTime();
        GameController c3 = controller(1, t3, 10, 1000, 1000, 1000);
        c3.table().setDeckFactory(() -> Deck.stacked(cards("Ad Kd Qs 7c Ac Kc Qc 2h 3c As Ks Qd 3d 9h 3h 4c")));
        c3.startHand();
        Check.isTrue(playHand(c3, t3), "hand over");
        t3.runUntil(c3::isResultVisible);
        Check.equal(0, c3.human().chips(), "you lost your last 10");
        Check.isTrue(c3.humanNeedsTokens() && !c3.canDealNextHand(), "you must add tokens");
        c3.startHand();
        Check.equal(1, c3.table().handNumber(), "no hand dealt while broke");
        c3.addTokens(500);
        Check.isTrue(c3.canDealNextHand(), "tokens unlock the next hand");
        c3.startHand();
        Check.equal(2, c3.table().handNumber(), "next hand dealt");
    }

    private static void manyHands() {
        VirtualTime time = new VirtualTime();
        GameController c = controller(11, time);
        boolean ok = true;
        int showdowns = 0;
        for (int h = 0; h < 150; h++) {
            if (c.human().chips() == 0) {
                c.addTokens(500);
            }
            long before = c.table().players().stream().mapToLong(Player::chips).sum();
            c.startHand();
            for (Player p : c.table().players()) {
                if (!p.isHuman() && p.holeCards().isEmpty()) {
                    ok = false; // every bot is dealt in (broke bots re-buy)
                }
            }
            ok &= playHand(c, time);
            time.runUntil(c::isResultVisible);
            showdowns += c.table().outcome().byFold() ? 0 : 1;
            long after = c.table().players().stream().mapToLong(Player::chips).sum();
            ok &= after >= before; // chips only grow through re-buys
        }
        Check.isTrue(ok, "every hand reached the end and chips were conserved");
        Check.isTrue(showdowns > 20, "some hands went to showdown (" + showdowns + ")");
    }
}
