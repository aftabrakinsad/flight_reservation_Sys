package frs.presentation.common;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Function;

/**
 * A text field that shows a live, filtered dropdown of matching items as the
 * user types (e.g. airports or airlines), without requiring an exact match —
 * free text is still accepted so callers can fall back to a flexible search.
 */
public class AutoCompleteField<T> extends JPanel {
    private final JTextField textField = new JTextField();
    private final JPopupMenu popup = new JPopupMenu();
    private final DefaultListModel<T> listModel = new DefaultListModel<>();
    private final JList<T> suggestionList = new JList<>(listModel);
    private final List<T> allItems;
    private final Function<T, String> labelFn;
    private final Function<T, String> matchFn;

    private T selected;
    private boolean suppressEvents = false;
    private Runnable onChange = () -> {};

    public AutoCompleteField(List<T> allItems, Function<T, String> labelFn, Function<T, String> matchFn) {
        super(new BorderLayout());
        this.allItems = allItems;
        this.labelFn = labelFn;
        this.matchFn = matchFn;

        add(textField, BorderLayout.CENTER);

        suggestionList.setFocusable(false);
        suggestionList.setCellRenderer((list, value, index, isSelected, hasFocus) -> {
            JLabel label = new JLabel(labelFn.apply(value));
            label.setOpaque(true);
            label.setBackground(isSelected ? Theme.PRIMARY : Color.WHITE);
            label.setForeground(isSelected ? Color.WHITE : Color.BLACK);
            label.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return label;
        });

        popup.setFocusable(false);
        popup.setBorder(BorderFactory.createLineBorder(Theme.MUTED_TEXT));
        popup.add(new JScrollPane(suggestionList, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER));

        textField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { onType(); }
            @Override public void removeUpdate(DocumentEvent e) { onType(); }
            @Override public void changedUpdate(DocumentEvent e) { onType(); }
        });

        textField.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                SwingUtilities.invokeLater(() -> popup.setVisible(false));
            }
        });

        textField.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (!popup.isVisible() || listModel.isEmpty()) return;
                int idx = suggestionList.getSelectedIndex();
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_DOWN -> {
                        suggestionList.setSelectedIndex(Math.min(idx + 1, listModel.size() - 1));
                        e.consume();
                    }
                    case KeyEvent.VK_UP -> {
                        suggestionList.setSelectedIndex(Math.max(idx - 1, 0));
                        e.consume();
                    }
                    case KeyEvent.VK_ENTER -> {
                        if (idx >= 0) selectSuggestion(listModel.get(idx));
                        popup.setVisible(false);
                        e.consume();
                    }
                    case KeyEvent.VK_ESCAPE -> popup.setVisible(false);
                    default -> { }
                }
            }
        });

        suggestionList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int idx = suggestionList.locationToIndex(e.getPoint());
                if (idx >= 0) {
                    selectSuggestion(listModel.get(idx));
                    popup.setVisible(false);
                }
            }
        });
    }

    private void onType() {
        if (suppressEvents) return;
        selected = null;

        String query = textField.getText().trim().toLowerCase();
        listModel.clear();
        if (!query.isEmpty()) {
            allItems.stream()
                    .filter(item -> matchFn.apply(item).toLowerCase().contains(query))
                    .limit(8)
                    .forEach(listModel::addElement);
        }

        if (listModel.isEmpty()) {
            popup.setVisible(false);
        } else {
            suggestionList.setSelectedIndex(0);
            popup.setPopupSize(Math.max(textField.getWidth(), 160), Math.min(listModel.size(), 6) * 26 + 8);
            if (textField.isShowing()) {
                popup.show(textField, 0, textField.getHeight());
            }
        }
        onChange.run();
    }

    private void selectSuggestion(T item) {
        selected = item;
        suppressEvents = true;
        textField.setText(labelFn.apply(item));
        suppressEvents = false;
        onChange.run();
    }

    /** The exact selected item, or null if the user hasn't picked a suggestion (free text instead). */
    public T getSelected() { return selected; }

    public String getText() { return textField.getText().trim(); }

    public void clear() {
        selected = null;
        suppressEvents = true;
        textField.setText("");
        suppressEvents = false;
    }

    public void setOnChange(Runnable onChange) { this.onChange = onChange; }

    public JTextField getTextField() { return textField; }
}
