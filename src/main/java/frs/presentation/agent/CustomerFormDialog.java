package frs.presentation.agent;

import frs.business.domain.Customer;
import frs.presentation.common.Theme;
import frs.util.Validation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Create/edit form for a (possibly walk-in) Customer. {@code existing} is null to create, non-null to edit. */
public class CustomerFormDialog extends JDialog {
    private final JTextField fullNameField = new JTextField(18);
    private final JTextField emailField = new JTextField(18);
    private final JTextField phoneField = new JTextField(14);
    private final JTextField addressField = new JTextField(20);
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved = false;
    private String fullName, email, phone, address;

    public CustomerFormDialog(Window owner, Customer existing) {
        super(owner, existing == null ? "Add Customer" : "Update Customer", ModalityType.APPLICATION_MODAL);

        if (existing != null) {
            fullNameField.setText(existing.getFullName());
            emailField.setText(existing.getEmail());
            phoneField.setText(existing.getPhone());
            addressField.setText(existing.getAddress());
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
        addRow(form, gbc, row++, "Full name:", fullNameField);
        addRow(form, gbc, row++, "Email:", emailField);
        addRow(form, gbc, row++, "Phone:", phoneField);
        addRow(form, gbc, row++, "Address:", addressField);
        content.add(form, BorderLayout.CENTER);

        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);

        JButton saveButton = new JButton(existing == null ? "Add customer" : "Save changes");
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
        setMinimumSize(new Dimension(360, 260));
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
        if (Validation.isBlank(fullNameField.getText())) { errorLabel.setText("Full name is required."); return; }
        if (!Validation.isBlank(emailField.getText()) && !Validation.isValidEmail(emailField.getText())) {
            errorLabel.setText("Email is not valid."); return;
        }
        if (!Validation.isBlank(phoneField.getText()) && !Validation.isValidPhone(phoneField.getText())) {
            errorLabel.setText("Phone is not valid."); return;
        }
        fullName = fullNameField.getText().trim();
        email = emailField.getText().trim();
        phone = phoneField.getText().trim();
        address = addressField.getText().trim();
        saved = true;
        dispose();
    }

    public boolean isSaved() { return saved; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
}
