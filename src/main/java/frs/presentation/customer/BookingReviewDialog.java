package frs.presentation.customer;

import frs.business.control.BookingController;
import frs.business.control.PromoQuote;
import frs.business.domain.Flight;
import frs.business.domain.Seat;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Review the current fare as the customer edits the promotion code. */
public class BookingReviewDialog extends JDialog {
    private final BookingController bookingController;
    private final Flight flight;
    private final Seat seat;

    private final JLabel fareLabel = new JLabel();
    private final JLabel discountLabel = new JLabel();
    private final JLabel taxLabel = new JLabel();
    private final JLabel totalLabel = new JLabel();
    private final JLabel codeStatusLabel = new JLabel(" ");
    private final JTextField promoField = new JTextField(14);
    private final JButton primaryButton = new JButton();

    private boolean confirmed = false;
    private String appliedPromoCode = "";
    private double currentTotal;

    public BookingReviewDialog(Window owner, BookingController bookingController, Flight flight, Seat seat) {
        super(owner, "Review Your Booking", ModalityType.APPLICATION_MODAL);
        this.bookingController = bookingController;
        this.flight = flight;
        this.seat = seat;

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(20, 24, 16, 24));
        content.setBackground(Color.WHITE);

        JLabel header = new JLabel(flight.getAirline() + " " + flight.getFlightNumber() + " — Seat "
                + seat.getLabel() + " (" + seat.getSeatClass() + ")");
        header.setFont(Theme.FONT_HEADER.deriveFont(16f));
        content.add(header, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridx = 0;
        int row = 0;
        addRow(form, gbc, row++, "Fare:", fareLabel);
        addRow(form, gbc, row++, "Discount:", discountLabel);
        addRow(form, gbc, row++, "Tax (5%):", taxLabel);
        totalLabel.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        addRow(form, gbc, row++, "Total:", totalLabel);

        gbc.gridy = row; gbc.gridx = 0;
        form.add(new JLabel("Promo code:"), gbc);
        JPanel promoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        promoRow.setOpaque(false);
        promoField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshQuote(promoField.getText()); }
            @Override public void removeUpdate(DocumentEvent e) { refreshQuote(promoField.getText()); }
            @Override public void changedUpdate(DocumentEvent e) { refreshQuote(promoField.getText()); }
        });
        JButton applyCodeButton = new JButton("Apply code");
        applyCodeButton.putClientProperty("JButton.buttonType", "roundRect");
        applyCodeButton.addActionListener(e -> {
            refreshQuote(promoField.getText());
            primaryButton.requestFocusInWindow();
        });
        promoRow.add(promoField);
        promoRow.add(applyCodeButton);
        form.add(promoRow, gbc);
        row++;
        gbc.gridx = 1; gbc.gridy = row;
        codeStatusLabel.setFont(Theme.FONT_LABEL);
        form.add(codeStatusLabel, gbc);

        content.add(form, BorderLayout.CENTER);

        primaryButton.putClientProperty("JButton.buttonType", "roundRect");
        primaryButton.setBackground(Theme.PRIMARY);
        primaryButton.setForeground(Color.WHITE);
        primaryButton.addActionListener(e -> {
            confirmed = true;
            dispose();
        });
        JButton cancelButton = new JButton("Cancel");
        cancelButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.addActionListener(e -> dispose());

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(cancelButton);
        buttonRow.add(primaryButton);
        content.add(buttonRow, BorderLayout.SOUTH);

        setContentPane(content);
        refreshQuote("");
        pack();
        setMinimumSize(new Dimension(380, 280));
        setLocationRelativeTo(owner);
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, JLabel valueLabel) {
        gbc.gridy = row;
        gbc.gridx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        form.add(valueLabel, gbc);
    }

    private void refreshQuote(String promoCode) {
        PromoQuote quote = bookingController.quote(flight, seat, promoCode);
        appliedPromoCode = quote.getAppliedPromotion() == null ? "" : quote.getAppliedPromotion().getCode();
        fareLabel.setText(String.format("$%.2f", quote.getPriceQuote().getBaseFare()));
        discountLabel.setText(String.format("-$%.2f", quote.getPriceQuote().getDiscount()));
        taxLabel.setText(String.format("$%.2f", quote.getPriceQuote().getTax()));
        currentTotal = quote.getPriceQuote().getTotal();
        totalLabel.setText(String.format("$%.2f", currentTotal));
        if (quote.isCodeRejected()) {
            codeStatusLabel.setText("Code not recognized this month.");
            codeStatusLabel.setForeground(new Color(0xD64545));
        } else if (quote.getAppliedPromotion() != null) {
            codeStatusLabel.setText("Code applied: -" + quote.getAppliedPromotion().getDiscountPercent() + "%");
            codeStatusLabel.setForeground(new Color(0x1E8E3E));
        } else {
            codeStatusLabel.setText(" ");
        }
        primaryButton.setText(currentTotal <= 0.0 ? "Confirm booking" : "Continue to payment");
    }

    public double getReviewedTotal() { return currentTotal; }
    public boolean isConfirmed() { return confirmed; }
    public String getAppliedPromoCode() { return appliedPromoCode; }
}
