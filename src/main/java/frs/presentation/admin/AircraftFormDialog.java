package frs.presentation.admin;

import frs.business.domain.Aircraft;
import frs.presentation.common.Theme;
import frs.util.Validation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Create/edit form for an Aircraft layout. {@code existing} is null to create, non-null to edit. */
public class AircraftFormDialog extends JDialog {
    private final JTextField modelField = new JTextField(16);
    private final JTextField rowsField = new JTextField(6);
    private final JTextField seatsPerRowField = new JTextField(6);
    private final JTextField firstRowsField = new JTextField(6);
    private final JTextField businessRowsField = new JTextField(6);
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved = false;
    private String model;
    private int rows, seatsPerRow, firstRows, businessRows;

    public AircraftFormDialog(Window owner, Aircraft existing) {
        super(owner, existing == null ? "Add Aircraft" : "Update Aircraft", ModalityType.APPLICATION_MODAL);

        if (existing != null) {
            modelField.setText(existing.getModel());
            rowsField.setText(String.valueOf(existing.getRows()));
            seatsPerRowField.setText(String.valueOf(existing.getSeatsPerRow()));
            firstRowsField.setText(String.valueOf(existing.getFirstRows()));
            businessRowsField.setText(String.valueOf(existing.getBusinessRows()));
        } else {
            firstRowsField.setText("0");
            businessRowsField.setText("0");
        }

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(20, 24, 16, 24));
        content.setBackground(Color.WHITE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        addRow(form, gbc, row++, "Model:", modelField);
        addRow(form, gbc, row++, "Rows:", rowsField);
        addRow(form, gbc, row++, "Seats per row (1-8):", seatsPerRowField);
        addRow(form, gbc, row++, "First-class rows:", firstRowsField);
        addRow(form, gbc, row++, "Business-class rows:", businessRowsField);
        content.add(form, BorderLayout.CENTER);

        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);

        JButton saveButton = new JButton(existing == null ? "Add aircraft" : "Save changes");
        saveButton.putClientProperty("JButton.buttonType", "roundRect");
        saveButton.setBackground(Theme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.addActionListener(e -> onSave());
        JButton cancelButton = new JButton("Cancel");
        cancelButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.addActionListener(e -> dispose());

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(errorLabel, BorderLayout.WEST);
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(cancelButton);
        buttonRow.add(saveButton);
        south.add(buttonRow, BorderLayout.EAST);
        content.add(south, BorderLayout.SOUTH);

        setContentPane(content);
        pack();
        setMinimumSize(new Dimension(340, 300));
        setLocationRelativeTo(owner);
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        form.add(field, gbc);
    }

    private void onSave() {
        if (Validation.isBlank(modelField.getText())) { errorLabel.setText("Model is required."); return; }
        Integer r = parsePositive(rowsField.getText());
        Integer spr = parsePositive(seatsPerRowField.getText());
        Integer fr = parseNonNegative(firstRowsField.getText());
        Integer br = parseNonNegative(businessRowsField.getText());
        if (r == null) { errorLabel.setText("Rows must be a positive whole number."); return; }
        if (spr == null || spr < 1 || spr > 8) { errorLabel.setText("Seats per row must be between 1 and 8."); return; }
        if (fr == null || br == null) { errorLabel.setText("First/business rows must be zero or a positive whole number."); return; }
        if (fr + br > r) { errorLabel.setText("First + business rows cannot exceed total rows."); return; }

        model = modelField.getText().trim();
        rows = r;
        seatsPerRow = spr;
        firstRows = fr;
        businessRows = br;
        saved = true;
        dispose();
    }

    private Integer parsePositive(String text) {
        try {
            int v = Integer.parseInt(text.trim());
            return v > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseNonNegative(String text) {
        try {
            int v = Integer.parseInt(text.trim());
            return v >= 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public boolean isSaved() { return saved; }
    public String getModel() { return model; }
    public int getRows() { return rows; }
    public int getSeatsPerRow() { return seatsPerRow; }
    public int getFirstRows() { return firstRows; }
    public int getBusinessRows() { return businessRows; }
}
