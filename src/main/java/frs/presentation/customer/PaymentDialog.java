package frs.presentation.customer;

import frs.business.control.PaymentController;
import frs.business.control.PaymentDetails;
import frs.business.control.PaymentResult;
import frs.business.domain.PaymentMethod;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.Year;

public class PaymentDialog extends JDialog {
    private enum Mode { NEW_RESERVATION, FARE_DIFFERENCE }

    private final PaymentController paymentController;
    private final int reservationId;
    private final double amountDue;
    private final Mode mode;

    private final JComboBox<PaymentMethod> methodCombo = new JComboBox<>(PaymentMethod.values());
    private final JTextField cardholderField = new JTextField(18);
    private final JTextField cardNumberField = new JTextField(18);
    private final JComboBox<Integer> monthCombo = new JComboBox<>();
    private final JComboBox<Integer> yearCombo = new JComboBox<>();
    private final JPasswordField cvvField = new JPasswordField(4);
    private final JLabel messageLabel = new JLabel(" ");
    private final JButton payButton = new JButton("Pay");
    private final JButton cancelButton = new JButton("Cancel");

    private boolean approved = false;

    private PaymentDialog(Window owner, PaymentController paymentController, int reservationId, double amountDue, Mode mode) {
        super(owner, "Payment", ModalityType.APPLICATION_MODAL);
        this.paymentController = paymentController;
        this.reservationId = reservationId;
        this.amountDue = amountDue;
        this.mode = mode;

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(20, 24, 16, 24));
        content.setBackground(Color.WHITE);

        JLabel amountLabel = new JLabel(String.format("Amount due: $%.2f", amountDue));
        amountLabel.setFont(Theme.FONT_HEADER.deriveFont(16f));
        content.add(amountLabel, BorderLayout.NORTH);

        for (int m = 1; m <= 12; m++) monthCombo.addItem(m);
        int currentYear = Year.now().getValue();
        for (int y = currentYear; y <= currentYear + 10; y++) yearCombo.addItem(y);
        // Default to the current month, so an untouched expiry is never already in the past.
        monthCombo.setSelectedItem(java.time.LocalDate.now().getMonthValue());

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        addField(form, gbc, row++, "Method:", methodCombo);
        addField(form, gbc, row++, "Cardholder:", cardholderField);
        addField(form, gbc, row++, "Card number:", cardNumberField);

        gbc.gridy = row++; gbc.gridx = 0;
        form.add(new JLabel("Expiry:"), gbc);
        JPanel expiryPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        expiryPanel.setOpaque(false);
        expiryPanel.add(monthCombo);
        expiryPanel.add(yearCombo);
        gbc.gridx = 1;
        form.add(expiryPanel, gbc);

        addField(form, gbc, row++, "CVV:", cvvField);

        content.add(form, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        JLabel hint = new JLabel("<html>Simulated payment. Test cards: 4111 1111 1111 1111 (approved),<br>4000 0000 0000 0002 (declined).</html>");
        hint.setFont(Theme.FONT_LABEL);
        hint.setForeground(Theme.MUTED_TEXT);
        south.add(hint, BorderLayout.NORTH);
        messageLabel.setFont(Theme.FONT_LABEL);
        south.add(messageLabel, BorderLayout.CENTER);

        payButton.putClientProperty("JButton.buttonType", "roundRect");
        payButton.setBackground(Theme.PRIMARY);
        payButton.setForeground(Color.WHITE);
        payButton.addActionListener(e -> submit());
        cancelButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.addActionListener(e -> dispose());
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(cancelButton);
        buttonRow.add(payButton);
        south.add(buttonRow, BorderLayout.SOUTH);
        content.add(south, BorderLayout.SOUTH);

        setContentPane(content);
        pack();
        setMinimumSize(new Dimension(380, 320));
        setLocationRelativeTo(owner);
    }

    private void addField(JPanel form, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        form.add(field, gbc);
    }

    private void submit() {
        PaymentDetails details = new PaymentDetails(
                (PaymentMethod) methodCombo.getSelectedItem(),
                cardholderField.getText(),
                cardNumberField.getText(),
                (Integer) monthCombo.getSelectedItem(),
                (Integer) yearCombo.getSelectedItem(),
                new String(cvvField.getPassword())
        );

        PaymentResult result = mode == Mode.NEW_RESERVATION
                ? paymentController.pay(reservationId, details)
                : paymentController.chargeDifference(reservationId, amountDue, details);

        switch (result.getOutcome()) {
            case APPROVED -> {
                approved = true;
                dispose();
            }
            case CLIENT_ERROR -> {
                messageLabel.setForeground(new Color(0xD64545));
                messageLabel.setText("<html>" + String.join("<br>", result.getClientErrors()) + "</html>");
            }
            case DECLINED_RETRYABLE -> {
                messageLabel.setForeground(new Color(0xD64545));
                messageLabel.setText(result.getPayment().getFailureReason()
                        + " (" + result.getRemainingAttempts() + " attempt(s) remaining)");
            }
            case DECLINED_FINAL -> {
                messageLabel.setForeground(new Color(0xD64545));
                String reason = result.getPayment() != null ? result.getPayment().getFailureReason() : "Payment declined.";
                messageLabel.setText("<html>" + reason + " No further attempts allowed.</html>");
                lockForm();
            }
            case HOLD_EXPIRED -> {
                messageLabel.setForeground(new Color(0xD64545));
                messageLabel.setText("This booking's hold has expired. Please search and book again.");
                lockForm();
            }
        }
    }

    private void lockForm() {
        payButton.setEnabled(false);
        methodCombo.setEnabled(false);
        cardholderField.setEnabled(false);
        cardNumberField.setEnabled(false);
        monthCombo.setEnabled(false);
        yearCombo.setEnabled(false);
        cvvField.setEnabled(false);
        cancelButton.setText("Close");
    }

    public boolean wasApproved() { return approved; }

    public static PaymentDialog forNewReservation(Window owner, PaymentController paymentController, int reservationId, double amountDue) {
        return new PaymentDialog(owner, paymentController, reservationId, amountDue, Mode.NEW_RESERVATION);
    }

    public static PaymentDialog forFareDifference(Window owner, PaymentController paymentController, int reservationId, double amountDue) {
        return new PaymentDialog(owner, paymentController, reservationId, amountDue, Mode.FARE_DIFFERENCE);
    }
}
