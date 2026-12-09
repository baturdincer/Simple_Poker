package simplepoker;

import java.util.ArrayList;
import java.util.List;
import simplepoker.model.Card;
import simplepoker.model.Suit;

/** Parses compact card notation for tests: {@code "Ah Kd 10c 5s"}. */
public final class Cards {
    private Cards() {
    }

    public static Card card(String text) {
        String rankText = text.substring(0, text.length() - 1).toUpperCase();
        int rank = switch (rankText) {
            case "J" -> Card.JACK;
            case "Q" -> Card.QUEEN;
            case "K" -> Card.KING;
            case "A" -> Card.ACE;
            default -> Integer.parseInt(rankText);
        };
        Suit suit = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
            case 's' -> Suit.SPADES;
            case 'h' -> Suit.HEARTS;
            case 'd' -> Suit.DIAMONDS;
            case 'c' -> Suit.CLUBS;
            default -> throw new IllegalArgumentException(text);
        };
        return new Card(rank, suit);
    }

    public static List<Card> cards(String text) {
        List<Card> list = new ArrayList<>();
        for (String part : text.trim().split("\\s+")) {
            list.add(card(part));
        }
        return list;
    }
}
