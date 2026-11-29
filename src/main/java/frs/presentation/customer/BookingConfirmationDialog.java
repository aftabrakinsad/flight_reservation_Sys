package frs.presentation.customer;

import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;

/** Shown right after a booking succeeds, displaying the confirmation summary built by BookingController. */
public class BookingConfirmationDialog extends JDialog {
    public BookingConfirmationDialog(Window owner, String confirmationCode, String confirmationSummary) {
        super(owner, "Booking Confirmed", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout());

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(24, 28, 20, 28));
        content.setBackground(Color.WHITE);

        JLabel icon = new JLabel("✅  Your booking is confirmed!");
        icon.setFont(Theme.FONT_HEADER);
        icon.setForeground(new Color(0x1E8E3E));
        content.add(icon, BorderLayout.NORTH);

        JTextArea summary = new JTextArea(confirmationSummary);
        summary.setEditable(false);
        summary.setOpaque(false);
        summary.setFont(Theme.FONT_BODY);
        content.add(summary, BorderLayout.CENTER);

        JButton saveButton = new JButton("Save as text file");
        saveButton.putClientProperty("JButton.buttonType", "roundRect");
        saveButton.addActionListener(e -> saveToFile(confirmationCode, confirmationSummary));

        JButton closeButton = new JButton("Close");
        closeButton.putClientProperty("JButton.buttonType", "roundRect");
        closeButton.setBackground(Theme.PRIMARY);
        closeButton.setForeground(Color.WHITE);
        closeButton.addActionListener(e -> dispose());
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(saveButton);
        buttonRow.add(closeButton);
        content.add(buttonRow, BorderLayout.SOUTH);

        setContentPane(content);
        pack();
        setMinimumSize(new Dimension(360, 220));
        setLocationRelativeTo(owner);
    }

    private void saveToFile(String confirmationCode, String summary) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("confirmation-" + confirmationCode + ".txt"));
        int choice = chooser.showSaveDialog(this);
        if (choice != JFileChooser.APPROVE_OPTION) return;
        try {
            Files.writeString(chooser.getSelectedFile().toPath(), summary);
            JOptionPane.showMessageDialog(this, "Saved.", "Save as text file", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not save the file: " + ex.getMessage(),
                    "Save failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
