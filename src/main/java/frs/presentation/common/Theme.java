package frs.presentation.common;

import java.awt.*;

/**
 * Shared visual identity for the app: one accent palette and a couple of
 * fonts, reused across screens instead of hard-coded colors per panel.
 */
public final class Theme {
    private Theme() {}

    public static final Color PRIMARY = new Color(0x2F6FED);
    public static final Color PRIMARY_DARK = new Color(0x1B3A8A);
    public static final Color ACCENT = new Color(0xFFB703);
    public static final Color SURFACE = Color.WHITE;
    public static final Color MUTED_TEXT = new Color(0x6B7280);

    public static final Font FONT_TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 26);
    public static final Font FONT_SUBTITLE = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    public static final Font FONT_LABEL = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    public static final Font FONT_BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 15);
    public static final Font FONT_HEADER = new Font(Font.SANS_SERIF, Font.BOLD, 20);
}
