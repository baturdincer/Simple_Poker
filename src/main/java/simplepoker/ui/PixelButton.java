package simplepoker.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;

/**
 * A chunky pixel-art button: notched corners, a hard outline and a solid "depth" row
 * underneath that disappears while the button is pressed.
 */
public final class PixelButton extends JComponent {
    /** Colour schemes taken from the card sprites and the table. */
    public enum Style {
        PRIMARY(Theme.GOLD, new Color(0xFFFF80), Theme.INK),
        SECONDARY(Theme.PAPER, new Color(0xFFF6C8), Theme.INK),
        DANGER(Theme.CARD_RED, new Color(0xFF7A7A), Theme.PAPER);

        final Color body;
        final Color hover;
        final Color text;

        Style(Color body, Color hover, Color text) {
            this.body = body;
            this.hover = hover;
            this.text = text;
        }
    }

    private static final int PX = 4;
    private static final int DEPTH = 4;

    private final List<ActionListener> listeners = new ArrayList<>();
    private Style style;
    private String text;
    private float fontSize = 26f;
    private boolean hover;
    private boolean pressed;
    private boolean highlighted;

    public PixelButton(String text, Style style) {
        this.text = text;
        this.style = style;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setFocusable(false);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) {
                    pressed = true;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                boolean fire = pressed && hover && isEnabled();
                pressed = false;
                repaint();
                if (fire) {
                    click();
                }
            }
        };
        addMouseListener(mouse);
    }

    public void addActionListener(ActionListener l) {
        listeners.add(l);
    }

    /** Fires the button as if it was clicked (no-op when disabled). */
    public void click() {
        if (!isEnabled()) {
            return;
        }
        ActionEvent e = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, text);
        for (ActionListener l : List.copyOf(listeners)) {
            l.actionPerformed(e);
        }
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        if (!text.equals(this.text)) {
            this.text = text;
            repaint();
        }
    }

    public void setStyle(Style style) {
        this.style = style;
        repaint();
    }

    public void setFontSize(float fontSize) {
        this.fontSize = fontSize;
        repaint();
    }

    /** Draws a blinking-free gold outline to draw attention (e.g. "add tokens"). */
    public void setHighlighted(boolean highlighted) {
        this.highlighted = highlighted;
        repaint();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setCursor(Cursor.getPredefinedCursor(enabled ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        int w = getWidth();
        int h = getHeight() - DEPTH;
        boolean enabled = isEnabled();
        int y = pressed && enabled ? DEPTH : 0;

        Color body = !enabled ? Theme.FELT_DARK : hover ? style.hover : style.body;
        Color outline = enabled ? Theme.INK : Theme.FELT_DEEP;
        Color textColor = enabled ? style.text : Theme.FELT_DEEP;

        if (!(pressed && enabled)) {
            PixelArt.notchedRect(g, 0, DEPTH, w, h, PX, outline); // depth row
        }
        PixelArt.panel(g, 0, y, w, h, PX, body, outline);
        if (enabled && !pressed) {
            g.setColor(new Color(255, 255, 255, 110));
            g.fillRect(PX * 2, y + PX, w - PX * 4, PX); // top shine
        }
        if (highlighted && enabled) {
            PixelArt.notchedFrame(g, PX, y + PX, w - 2 * PX, h - 2 * PX, PX, Theme.GOLD);
        }

        Font font = Theme.fontFor(text, fontSize);
        FontMetrics fm = g.getFontMetrics(font);
        int tx = (w - fm.stringWidth(text)) / 2;
        int ty = y + (h - fm.getHeight()) / 2 + fm.getAscent();
        g.setFont(font);
        g.setColor(textColor);
        g.drawString(text, tx, ty);
    }
}
