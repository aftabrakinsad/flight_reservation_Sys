package frs.presentation.common;

import frs.business.control.AuthController;
import frs.business.domain.User;

import javax.swing.*;
import java.awt.*;

/**
 * Shared base for every role's dashboard: a header, then a tab bar whose
 * tabs each reload their own data lazily, only when selected (if they
 * implement Refreshable), instead of all up front. Subclasses call addTab(...)
 * from their own constructor body (not from an overridden method invoked by
 * this constructor, which would run before the subclass's own fields are set).
 */
public abstract class DashboardView extends JPanel {
    protected final JTabbedPane tabs = new JTabbedPane();

    protected DashboardView(User user, AuthController authController, Runnable onLogout) {
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        add(new AppHeaderPanel(user, authController, onLogout), BorderLayout.NORTH);

        tabs.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD, 13f));
        tabs.addChangeListener(e -> {
            Component selected = tabs.getSelectedComponent();
            if (selected instanceof Refreshable refreshable) {
                refreshable.refresh();
            }
        });
        add(tabs, BorderLayout.CENTER);
    }

    protected void addTab(String title, Component component) {
        tabs.addTab(title, component);
    }
}
