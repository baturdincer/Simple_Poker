package simplepoker.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.OptionalInt;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/**
 * Pixel-art dialog to add simulation tokens: optional quick amounts plus a custom amount.
 */
public final class TokenDialog extends JDialog {
    public static final int MAX_TOKENS = 1_000_000;
    private static final int W = 560;

    private final JTextField field = new JTextField();
    private final String title;
    private String message;
    private boolean invalid;
    private OptionalInt result = OptionalInt.empty();

    TokenDialog(Window owner, String title, String message, int[] presets) {
        super(owner, ModalityType.APPLICATION_MODAL);
        this.title = title;
        this.message = message;
        setUndecorated(true);

        int y = 112;
        JPanel content = new JPanel(null) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics;
                PixelArt.panel(g, 0, 0, getWidth(), getHeight(), 6, Theme.FELT, Theme.INK);
                PixelArt.notchedFrame(g, 10, 10, getWidth() - 20, getHeight() - 20, 4, Theme.FELT_DARK);
                PixelArt.centeredShadowText(g, TokenDialog.this.title, getWidth() / 2, 56, Theme.font(38), Theme.GOLD, Theme.SHADOW, 3);
                PixelArt.centeredShadowText(g, TokenDialog.this.message, getWidth() / 2, 92, Theme.fontFor(TokenDialog.this.message, 20),
                        invalid ? Theme.CARD_RED : Theme.PAPER, Theme.SHADOW, 2);
            }
        };
        content.setOpaque(false);

        if (presets.length > 0) {
            int bw = (W - 80 - (presets.length - 1) * 12) / presets.length;
            for (int i = 0; i < presets.length; i++) {
                int amount = presets[i];
                PixelButton b = new PixelButton("+" + amount, PixelButton.Style.PRIMARY);
                b.setBounds(40 + i * (bw + 12), y, bw, 60);
                b.addActionListener(e -> finish(amount));
                content.add(b);
            }
            y += 80;
        }

        field.setFont(Theme.font(28));
        field.setForeground(Theme.INK);
        field.setBackground(Theme.PAPER);
        field.setCaretColor(Theme.INK);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.INK, 4),
                BorderFactory.createEmptyBorder(2, 12, 2, 12)));
        field.setBounds(40, y, 270, 56);
        field.addActionListener(e -> submitField());
        content.add(field);

        PixelButton add = new PixelButton("ADD", PixelButton.Style.PRIMARY);
        add.setBounds(326, y, 194, 60);
        add.addActionListener(e -> submitField());
        content.add(add);
        y += 80;

        PixelButton cancel = new PixelButton("CANCEL", PixelButton.Style.SECONDARY);
        cancel.setBounds(W - 40 - 194, y, 194, 56);
        cancel.addActionListener(e -> dispose());
        content.add(cancel);
        y += 80;

        content.setPreferredSize(new Dimension(W, y));
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setContentPane(new JPanel(new BorderLayout()));
        getContentPane().add(content);
        pack();
    }

    /** Shows the dialog and returns the chosen amount, or empty if cancelled. */
    public static OptionalInt ask(Component parent, String title, String message, int... presets) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        if (parent instanceof Window w) {
            owner = w;
        }
        TokenDialog d = new TokenDialog(owner, title, message, presets);
        d.setLocationRelativeTo(owner);
        d.field.requestFocusInWindow();
        d.setVisible(true);
        return d.result;
    }

    private void submitField() {
        OptionalInt parsed = parse(field.getText());
        if (parsed.isPresent()) {
            finish(parsed.getAsInt());
        } else {
            invalid = true;
            message = "Enter a whole number from 1 to " + String.format("%,d", MAX_TOKENS);
            repaint();
        }
    }

    static OptionalInt parse(String text) {
        try {
            int value = Integer.parseInt(text.trim().replace(",", "").replace(".", ""));
            return value >= 1 && value <= MAX_TOKENS ? OptionalInt.of(value) : OptionalInt.empty();
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    private void finish(int amount) {
        result = OptionalInt.of(amount);
        dispose();
    }
}
