package simplepoker.ui;

import java.awt.BorderLayout;
import javax.swing.JFrame;
import javax.swing.JPanel;

/** Main window: the table on top, the action bar below. */
public final class PokerFrame extends JFrame {
    private final TablePanel tablePanel;
    private final ControlBar controlBar;

    public PokerFrame(GameController controller) {
        super("Simple Poker");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        tablePanel = new TablePanel(controller);
        controlBar = new ControlBar(controller);
        JPanel root = new JPanel(new BorderLayout());
        root.add(tablePanel, BorderLayout.CENTER);
        root.add(controlBar, BorderLayout.SOUTH);
        setContentPane(root);
        pack();
        setLocationRelativeTo(null);

        controller.addListener(() -> {
            tablePanel.repaint();
            controlBar.refresh();
        });
    }

    public TablePanel tablePanel() {
        return tablePanel;
    }

    public ControlBar controlBar() {
        return controlBar;
    }
}
