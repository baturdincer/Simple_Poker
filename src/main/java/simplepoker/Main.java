package simplepoker;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.swing.SwingUtilities;
import simplepoker.ai.AiStrategy;
import simplepoker.ai.BotAi;
import simplepoker.ai.Personality;
import simplepoker.engine.Player;
import simplepoker.engine.PokerTable;
import simplepoker.ui.GameController;
import simplepoker.ui.PokerFrame;
import simplepoker.ui.Scheduler;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Random random = new Random();
            int chips = PokerTable.STARTING_CHIPS;
            Player you = new Player("Player 1", true, chips);
            Player rocky = new Player("Rocky", false, chips);
            Player blaze = new Player("Blaze", false, chips);
            Player lucky = new Player("Lucky", false, chips);
            // seats clockwise: you (bottom), left, top, right
            PokerTable table = new PokerTable(List.of(you, rocky, blaze, lucky), random);
            Map<Player, AiStrategy> bots = new LinkedHashMap<>();
            bots.put(rocky, new BotAi(random, Personality.TIGHT));
            bots.put(blaze, new BotAi(random, Personality.AGGRESSIVE));
            bots.put(lucky, new BotAi(random, Personality.LOOSE));
            long start = System.nanoTime();
            GameController controller = new GameController(table, you, bots, Scheduler.swing(),
                    () -> (System.nanoTime() - start) / 1_000_000, random);
            new PokerFrame(controller).setVisible(true);
            controller.startHand();
        });
    }
}
