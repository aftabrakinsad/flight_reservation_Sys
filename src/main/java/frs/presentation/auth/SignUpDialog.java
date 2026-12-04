package frs.presentation.auth;

import frs.business.control.AuthController;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.Arrays;

/**
 * Boundary for the "Create customer profile" use case: lets a new customer
 * create their own login. All rules are enforced by AuthController.registerCustomer;
 * this dialog only checks that the two password fields match.
 */
public class SignUpDialog extends JDialog {
    private final AuthController authController;
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JPasswordField confirmField = new JPasswordField(18);
    private final JTextField fullNameField = new JTextField(18);
    private final JTextField emailField = new JTextField(18);
    private final JTextField phoneField = new JTextField(14);
    private final JTextField addressField = new JTextField(20);
    private final JLabel errorLabel = new JLabel(" ");

    private boolean created = false;
    private String username;
    private char[] password;

    public SignUpDialog(Window owner, AuthController authController) {
        super(owner, "Create Account", ModalityType.APPLICATION_MODAL);
        this.authController = authController;

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(20, 24, 16, 24));
        content.setBackground(Color.WHITE);

        JLabel heading = new JLabel("Create your customer account");
        heading.setFont(Theme.FONT_HEADER);
        heading.setForeground(Theme.PRIMARY_DARK);
        content.add(heading, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        addRow(form, gbc, row++, "Username:", usernameField);
        addRow(form, gbc, row++, "Password:", passwordField);
        addRow(form, gbc, row++, "Confirm password:", confirmField);
        addRow(form, gbc, row++, "Full name:", fullNameField);
        addRow(form, gbc, row++, "Email:", emailField);
        addRow(form, gbc, row++, "Phone (optional):", phoneField);
        addRow(form, gbc, row++, "Address (optional):", addressField);
        content.add(form, BorderLayout.CENTER);

        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);

        JButton createButton = new JButton("Create account");
        createButton.putClientProperty("JButton.buttonType", "roundRect");
        createButton.setBackground(Theme.PRIMARY);
        createButton.setForeground(Color.WHITE);
        createButton.addActionListener(e -> onCreate());
        JButton cancelButton = new JButton("Cancel");
        cancelButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(createButton);

        JPanel south = new JPanel(new BorderLayout(0, 6));
        south.setOpaque(false);
        south.add(errorLabel, BorderLayout.NORTH);
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(cancelButton);
        buttonRow.add(createButton);
        south.add(buttonRow, BorderLayout.SOUTH);
        content.add(south, BorderLayout.SOUTH);

        setContentPane(content);
        pack();
        setMinimumSize(new Dimension(440, getHeight()));
        setLocationRelativeTo(owner);
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1;
        form.add(field, gbc);
    }

    private void onCreate() {
        char[] typed = passwordField.getPassword();
        char[] confirm = confirmField.getPassword();
        boolean same = Arrays.equals(typed, confirm);
        Arrays.fill(confirm, '\0');
        if (!same) {
            Arrays.fill(typed, '\0');
            errorLabel.setText("The two passwords do not match.");
            return;
        }
        try {
            authController.registerCustomer(usernameField.getText(), new String(typed), fullNameField.getText(),
                    emailField.getText(), phoneField.getText(), addressField.getText());
        } catch (IllegalArgumentException e) {
            Arrays.fill(typed, '\0');
            errorLabel.setText(e.getMessage());
            return;
        }
        username = usernameField.getText().trim();
        password = typed;
        created = true;
        dispose();
    }

    public boolean isCreated() { return created; }
    public String getUsername() { return username; }

    /** Returns the new password once, for signing straight in, then clears it. */
    public String takePassword() {
        String value = password == null ? "" : new String(password);
        if (password != null) {
            Arrays.fill(password, '\0');
            password = null;
        }
        return value;
    }
}
