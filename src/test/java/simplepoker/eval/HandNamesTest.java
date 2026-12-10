package simplepoker.eval;

import static simplepoker.Cards.cards;

import java.util.Optional;
import java.util.Random;
import simplepoker.Check;
import simplepoker.engine.ActionType;
import simplepoker.engine.HandOutcome;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.model.Card;
import simplepoker.model.Deck;

public final class HandNamesTest {
    private HandNamesTest() {
    }

    public static void run() {
        Check.group("HandResult: descriptive names");
        name("Ah Kd 9c 5s 2h", "Ace High");
        name("Kh Ks 5d 9c 2h", "Pair of Kings");
        name("Kh Ks 5d 5c 9h", "Two Pair, Kings and Fives");
        name("6h 6s 6d 9c 2h", "Three of a Kind, Sixes");
        name("Ah 2s 3d 4c 5h", "Straight, Five High");
        name("10h Js Qd Kc Ah", "Straight, Ace High");
        name("Ah Jh 8h 4h 2h", "Flush, Ace High");
        name("Kh Ks Kd 5c 5h", "Full House, Kings over Fives");
        name("7s 7h 7d 7c Ah", "Four of a Kind, Sevens");
        name("9h 8h 7h 6h 5h", "Straight Flush, Nine High");
        name("Ah Kh Qh Jh 10h", "Royal Flush");

        Check.group("HandResult: deciding kicker");
        kicker("As Ad Kc 7h 2s", "Ah Ac Qd 7s 2c", "Kc", "pair of aces, king kicker beats queen");
        kicker("Ah Ac Qd 7s 2c", "As Ad Kc 7h 2s", "Qd", "the losing hand's kicker is the queen");
        kicker("Ah Kd 9c 5s 2h", "As Qd 9h 5c 2d", "Kd", "ace high, king kicker");
        kicker("Ah Kd 9c 5s 2h", "As Kc 8h 5c 2d", "9c", "ace-king high, decided by the nine");
        kicker("Kh Ks 5d 5c 9h", "Kd Kc 5h 5s 8d", "9h", "same two pair, nine kicker");
        kicker("7s 7h 7d Kc 2h", "7c 7h 7d Qc 2s", "Kc", "same trips from the board, king kicker");
        kicker("Ah Kd 9c 5s 2h", "Kh Qd 9h 5c 2d", null, "ace beats king: no kicker");
        kicker("Kh Ks 5d 9c 2h", "Qh Qs 5c 9h 2d", null, "kings beat queens: no kicker");
        kicker("Kh Ks 5d 9c 2h", "Ah Kd 9h 5c 2d", null, "different categories: no kicker");
        kicker("Ah Kd 9c 5s 2h", "As Kc 9h 5c 2d", null, "equal hands: no kicker");
        kicker("Ah Jh 8h 4h 2h", "As Js 7s 4s 2s", null, "flushes use all five cards: no kicker");

        Check.group("HandOutcome: kicker at showdown");
        PokerTable t = new PokerTable(new Player("P1", true, 1000), new Player("P2", false, 1000), new Random(1));
        // seat1 Qc, seat0 Kc, seat1 3d, seat0 2d, burn, board Ah Ad 7s
        t.setDeckFactory(() -> Deck.stacked(cards("Qc Kc 3d 2d 9s Ah Ad 7s")));
        t.startHand();
        t.act(ActionType.CALL, 0);
        t.act(ActionType.CHECK, 0);
        t.act(ActionType.CHECK, 0);
        t.act(ActionType.CHECK, 0);
        HandOutcome o = t.outcome();
        Player p1 = t.players().get(0);
        Player p2 = t.players().get(1);
        Check.isTrue(o.isWinner(p1), "king kicker wins");
        Check.equal(Optional.of(cards("Kc").get(0)), o.kickerOf(p1), "winner's kicker");
        Check.equal(Optional.of(cards("Qc").get(0)), o.kickerOf(p2), "loser's kicker");
        Check.isTrue(t.log().get(t.log().size() - 1).endsWith("King kicker"), "log names the kicker: " + t.log().get(t.log().size() - 1));
    }

    private static void name(String hand, String expected) {
        Check.equal(expected, HandEvaluator.evaluate(cards(hand)).name(), hand);
    }

    private static void kicker(String a, String b, String expected, String label) {
        Optional<Card> k = HandEvaluator.evaluate(cards(a)).kickerAgainst(HandEvaluator.evaluate(cards(b)));
        Check.equal(expected == null ? Optional.empty() : Optional.of(cards(expected).get(0)), k, label);
    }
}
