package frs.presentation.common;

import javax.swing.*;
import java.awt.*;

/** A JPanel that paints a diagonal two-tone gradient instead of a flat background. */
public class GradientPanel extends JPanel {
    private final Color from;
    private final Color to;

    public GradientPanel(LayoutManager layout, Color from, Color to) {
        super(layout);
        this.from = from;
        this.to = to;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setPaint(new GradientPaint(0, 0, from, getWidth(), getHeight(), to));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }
}
