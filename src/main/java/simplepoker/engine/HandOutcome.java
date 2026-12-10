package simplepoker.engine;

import java.util.Comparator;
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
 * @param winners     players who won chips, biggest payout first
 * @param hands       best hands of the players at showdown; empty when everyone else folded
 * @param pot         total chips awarded
 * @param payouts     chips each winner received
 * @param uncontested true when everyone else folded and the pot went to the last player
 * @param pots        the main pot and any side pots, in order
 */
public record HandOutcome(List<Player> winners, Map<Player, HandResult> hands, int pot,
                          Map<Player, Integer> payouts, boolean uncontested, List<Pot> pots) {

    /** One pot: its size, who could win it and who did. */
    public record Pot(int amount, List<Player> eligible, List<Player> winners) {
        public Pot {
            eligible = List.copyOf(eligible);
            winners = List.copyOf(winners);
        }
    }

    public HandOutcome {
        winners = List.copyOf(winners);
        hands = Map.copyOf(hands);
        payouts = Map.copyOf(payouts);
        pots = List.copyOf(pots);
    }

    /** True when the pot was won without a showdown. */
    public boolean byFold() {
        return uncontested;
    }

    /** True when two or more players share the best hand. */
    public boolean isSplit() {
        return !uncontested && topPlayers().size() > 1;
    }

    public boolean isWinner(Player player) {
        return payouts.containsKey(player);
    }

    public int payout(Player player) {
        return payouts.getOrDefault(player, 0);
    }

    public HandResult handOf(Player player) {
        return hands.get(player);
    }

    /** The best hand at showdown, or {@code null} when nobody had to show. */
    public HandResult winningHand() {
        return hands.values().stream().max(Comparator.naturalOrder()).orElse(null);
    }

    /** Players holding the best hand at showdown. */
    public List<Player> topPlayers() {
        HandResult best = winningHand();
        return best == null ? List.of() : hands.entrySet().stream()
                .filter(e -> e.getValue().score() == best.score())
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * The kicker that decided {@code player}'s showdown: for the best hand it is compared
     * with the next best hand, for any other hand with the best one. Empty when the
     * combination itself decided, on a split, or without a showdown.
     */
    public Optional<Card> kickerOf(Player player) {
        HandResult mine = hands.get(player);
        HandResult best = winningHand();
        if (mine == null || best == null) {
            return Optional.empty();
        }
        HandResult other;
        if (mine.score() == best.score()) {
            other = hands.values().stream()
                    .filter(h -> h.score() < best.score())
                    .max(Comparator.naturalOrder())
                    .orElse(null);
        } else {
            other = best;
        }
        return other == null ? Optional.empty() : mine.kickerAgainst(other);
    }

    /** Cards of the best hand(s); empty without a showdown. */
    public Set<Card> winningCards() {
        Set<Card> cards = new LinkedHashSet<>();
        for (Player p : topPlayers()) {
            cards.addAll(hands.get(p).combination());
        }
        return cards;
    }
}
