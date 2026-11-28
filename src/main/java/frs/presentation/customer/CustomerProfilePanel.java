package frs.presentation.customer;

import frs.business.control.CustomerController;
import frs.business.domain.Customer;
import frs.presentation.common.Theme;
import frs.util.Validation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Boundary class for the self-service half of FR 3.3 Customer Management:
 * a logged-in customer viewing and editing their own profile. (Agent-side
 * management of other customers' profiles is a separate, later PR.)
 */
public class CustomerProfilePanel extends JPanel {
    public CustomerProfilePanel(CustomerController customerController, Customer customer) {
        setLayout(new GridBagLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(28, 32, 28, 32));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 0, 6, 0);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.weightx = 1;

        JLabel title = new JLabel("My Profile");
        title.setFont(Theme.FONT_HEADER);
        gbc.gridy = 0;
        form.add(title, gbc);

        JLabel loyalty = new JLabel(customer.getLoyaltyPoints() + " loyalty points");
        loyalty.setFont(Theme.FONT_SUBTITLE);
        loyalty.setForeground(Theme.MUTED_TEXT);
        gbc.gridy = 1;
        gbc.insets = new Insets(2, 0, 16, 0);
        form.add(loyalty, gbc);

        JTextField fullNameField = new JTextField(nullToEmpty(customer.getFullName()));
        JTextField emailField = new JTextField(nullToEmpty(customer.getEmail()));
        JTextField phoneField = new JTextField(nullToEmpty(customer.getPhone()));
        JTextField addressField = new JTextField(nullToEmpty(customer.getAddress()));

        JCheckBox setDobCheckBox = new JCheckBox("Set date of birth", customer.getDateOfBirth() != null);
        JSpinner dobSpinner = new JSpinner(new SpinnerDateModel());
        dobSpinner.setEditor(new JSpinner.DateEditor(dobSpinner, "yyyy-MM-dd"));
        if (customer.getDateOfBirth() != null) {
            try {
                LocalDate dob = LocalDate.parse(customer.getDateOfBirth());
                dobSpinner.setValue(Date.from(dob.atStartOfDay(ZoneId.systemDefault()).toInstant()));
            } catch (Exception ignored) {
                // leave spinner at its default if the stored value is somehow malformed
            }
        }
        dobSpinner.setEnabled(setDobCheckBox.isSelected());
        setDobCheckBox.addActionListener(e -> dobSpinner.setEnabled(setDobCheckBox.isSelected()));

        int row = 2;
        gbc.insets = new Insets(4, 0, 2, 0);
        row = addField(form, gbc, row, "Full Name", fullNameField);
        row = addField(form, gbc, row, "Email", emailField);
        row = addField(form, gbc, row, "Phone", phoneField);
        row = addField(form, gbc, row, "Address", addressField);

        gbc.gridy = row++;
        gbc.insets = new Insets(10, 0, 2, 0);
        form.add(setDobCheckBox, gbc);
        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 10, 0);
        form.add(dobSpinner, gbc);

        JLabel statusLabel = new JLabel(" ");
        statusLabel.setFont(Theme.FONT_LABEL);
        gbc.gridy = row++;
        gbc.insets = new Insets(4, 0, 10, 0);
        form.add(statusLabel, gbc);

        JButton saveButton = new JButton("Save Changes");
        saveButton.putClientProperty("JButton.buttonType", "roundRect");
        saveButton.setBackground(Theme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.setFocusPainted(false);
        gbc.gridy = row;
        form.add(saveButton, gbc);

        saveButton.addActionListener(e -> {
            List<String> errors = new ArrayList<>();
            String fullName = fullNameField.getText().trim();
            String email = emailField.getText().trim();
            String phone = phoneField.getText().trim();
            String address = addressField.getText().trim();

            if (Validation.isBlank(fullName)) {
                errors.add("Full name is required.");
            }
            if (Validation.isBlank(email)) {
                errors.add("Email is required.");
            } else if (!Validation.isValidEmail(email)) {
                errors.add("Email format looks invalid.");
            }
            if (!phone.isEmpty() && !Validation.isValidPhone(phone)) {
                errors.add("Phone number format looks invalid.");
            }

            String dateOfBirth = null;
            if (setDobCheckBox.isSelected()) {
                Date spinnerDate = (Date) dobSpinner.getValue();
                LocalDate dob = spinnerDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
                if (!Validation.isPastOrToday(dob)) {
                    errors.add("Date of birth cannot be in the future.");
                } else {
                    dateOfBirth = dob.toString();
                }
            }

            if (!errors.isEmpty()) {
                statusLabel.setForeground(new Color(0xD64545));
                statusLabel.setText(String.join("  ", errors));
                return;
            }

            customer.setFullName(fullName);
            customer.setEmail(email);
            customer.setPhone(phone.isEmpty() ? null : phone);
            customer.setAddress(address.isEmpty() ? null : address);
            customer.setDateOfBirth(dateOfBirth);
            customerController.updateProfile(customer);

            statusLabel.setForeground(new Color(0x1E8E3E));
            statusLabel.setText("Profile updated.");
        });

        GridBagConstraints outer = new GridBagConstraints();
        outer.gridx = 0;
        outer.gridy = 0;
        outer.anchor = GridBagConstraints.NORTH;
        form.setPreferredSize(new Dimension(420, form.getPreferredSize().height));
        add(form, outer);
    }

    private int addField(JPanel form, GridBagConstraints gbc, int row, String label, JTextField field) {
        JLabel l = new JLabel(label);
        l.setFont(Theme.FONT_LABEL);
        gbc.gridy = row++;
        gbc.insets = new Insets(8, 0, 2, 0);
        form.add(l, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(0, 0, 0, 0);
        form.add(field, gbc);
        return row;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
