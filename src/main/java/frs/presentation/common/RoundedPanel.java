package frs.presentation.common;

import javax.swing.*;
import java.awt.*;

/** A JPanel painted as a rounded, flat-elevated "card" — used to frame content on top of a GradientPanel. */
public class RoundedPanel extends JPanel {
    private final int arc;
    private final Color background;

    public RoundedPanel(LayoutManager layout, int arc, Color background) {
        super(layout);
        this.arc = arc;
        this.background = background;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(0, 0, 0, 30));
        g2.fillRoundRect(4, 6, getWidth() - 8, getHeight() - 8, arc, arc);
        g2.setColor(background);
        g2.fillRoundRect(0, 0, getWidth() - 4, getHeight() - 8, arc, arc);
        g2.dispose();
        super.paintComponent(g);
    }
}
