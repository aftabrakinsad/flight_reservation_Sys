package frs.presentation.admin;

import frs.business.domain.Airport;
import frs.presentation.common.Theme;
import frs.util.Validation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Create/edit form for an Airport. {@code existing} is null to create, non-null to edit (code is then locked). */
public class AirportFormDialog extends JDialog {
    private final JTextField codeField = new JTextField(6);
    private final JTextField cityField = new JTextField(16);
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved = false;
    private String code;
    private String city;

    public AirportFormDialog(Window owner, Airport existing) {
        super(owner, existing == null ? "Add Airport" : "Update Airport", ModalityType.APPLICATION_MODAL);

        if (existing != null) {
            codeField.setText(existing.getCode());
            codeField.setEditable(false);
            cityField.setText(existing.getCity());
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
        gbc.gridy = 0; gbc.gridx = 0;
        form.add(new JLabel("Code (3 letters):"), gbc);
        gbc.gridx = 1;
        form.add(codeField, gbc);
        gbc.gridy = 1; gbc.gridx = 0;
        form.add(new JLabel("City:"), gbc);
        gbc.gridx = 1;
        form.add(cityField, gbc);
        content.add(form, BorderLayout.CENTER);

        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);

        JButton saveButton = new JButton(existing == null ? "Add airport" : "Save changes");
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
        setMinimumSize(new Dimension(300, 200));
        setLocationRelativeTo(owner);
    }

    private void onSave() {
        if (!Validation.isValidAirportCode(codeField.getText())) {
            errorLabel.setText("Code must be exactly 3 letters.");
            return;
        }
        if (Validation.isBlank(cityField.getText())) {
            errorLabel.setText("City is required.");
            return;
        }
        code = codeField.getText().trim().toUpperCase();
        city = cityField.getText().trim();
        saved = true;
        dispose();
    }

    public boolean isSaved() { return saved; }
    public String getCode() { return code; }
    public String getCity() { return city; }
}
