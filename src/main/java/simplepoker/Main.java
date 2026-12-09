package simplepoker;

import java.util.Random;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import simplepoker.ui.ClassicTablePanel;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Simple Poker");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new ClassicTablePanel(new Random()));
            frame.setResizable(false);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
