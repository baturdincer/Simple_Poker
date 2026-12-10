package simplepoker.engine;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import simplepoker.eval.HandResult;
import simplepoker.model.Card;

/**
 * How a hand ended.
 *
 * @param winners players who won (two on a split pot)
 * @param hands   evaluated hands at showdown; empty when the hand ended with a fold
 * @param pot     total pot that was awarded
 * @param payouts chips each winner received
 * @param folder  the player who folded, or {@code null} at showdown
 */
public record HandOutcome(List<Player> winners, Map<Player, HandResult> hands, int pot,
                          Map<Player, Integer> payouts, Player folder) {

    public HandOutcome {
        winners = List.copyOf(winners);
        hands = Map.copyOf(hands);
        payouts = Map.copyOf(payouts);
    }

    public boolean byFold() {
        return folder != null;
    }

    public boolean isSplit() {
        return winners.size() > 1;
    }

    public boolean isWinner(Player player) {
        return winners.contains(player);
    }

    public HandResult handOf(Player player) {
        return hands.get(player);
    }

    /** The winning hand at showdown (on a split both hands are equal), or {@code null}. */
    public HandResult winningHand() {
        return byFold() ? null : hands.get(winners.get(0));
    }

    /**
     * The kicker that decided the showdown for {@code player}'s hand against the other hand,
     * e.g. the king in A-A-K vs A-A-Q. Empty after a fold, on a split, or when the
     * combination itself decided.
     */
    public Optional<Card> kickerOf(Player player) {
        HandResult mine = hands.get(player);
        if (mine == null) {
            return Optional.empty();
        }
        return hands.entrySet().stream()
                .filter(e -> e.getKey() != player)
                .findFirst()
                .flatMap(e -> mine.kickerAgainst(e.getValue()));
    }

    /** Cards that form the winning combination(s); empty when the hand ended with a fold. */
    public Set<Card> winningCards() {
        Set<Card> cards = new LinkedHashSet<>();
        if (!byFold()) {
            for (Player w : winners) {
                cards.addAll(hands.get(w).combination());
            }
        }
        return cards;
    }
}
