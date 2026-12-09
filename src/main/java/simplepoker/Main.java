package simplepoker;

import java.util.Random;
import javax.swing.SwingUtilities;
import simplepoker.ai.EquityAi;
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
            Player you = new Player("Player 1", true, PokerTable.STARTING_CHIPS);
            Player computer = new Player("Player 2", false, PokerTable.STARTING_CHIPS);
            PokerTable table = new PokerTable(you, computer, random);
            GameController controller = new GameController(table, you, computer, new EquityAi(random), Scheduler.swing());
            new PokerFrame(controller).setVisible(true);
            controller.startHand();
        });
    }
}
