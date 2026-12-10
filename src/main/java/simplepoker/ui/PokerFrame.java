package simplepoker.ui;

import java.awt.BorderLayout;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;

/** Main window: the table on top, the action bar below. Repaints ~30 times a second for the animations. */
public final class PokerFrame extends JFrame {
    private final TablePanel tablePanel;
    private final ControlBar controlBar;
    private final Timer animation;

    public PokerFrame(GameController controller) {
        super("Simple Poker");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);
        setIconImages(AppIcon.images());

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
        animation = new Timer(33, e -> tablePanel.repaint());
        animation.start();
    }

    @Override
    public void dispose() {
        animation.stop();
        super.dispose();
    }

    public TablePanel tablePanel() {
        return tablePanel;
    }

    public ControlBar controlBar() {
        return controlBar;
    }
}
