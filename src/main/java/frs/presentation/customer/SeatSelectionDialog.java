package frs.presentation.customer;

import frs.business.domain.Aircraft;
import frs.business.domain.Seat;
import frs.business.domain.SeatClass;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Modal seat picker: a color-coded grid of toggle buttons, one per seat, taken seats disabled. */
public class SeatSelectionDialog extends JDialog {
    private final ButtonGroup group = new ButtonGroup();
    private Seat selectedSeat;
    private boolean confirmed = false;
    private final JLabel selectionLabel = new JLabel("No seat selected");

    public SeatSelectionDialog(Window owner, Aircraft aircraft, List<String> takenSeatLabels, String exemptSeatLabel) {
        super(owner, "Select a Seat", ModalityType.APPLICATION_MODAL);
        Set<String> taken = new java.util.HashSet<>();
        for (String label : takenSeatLabels) {
            if (exemptSeatLabel == null || !label.equalsIgnoreCase(exemptSeatLabel)) {
                taken.add(label.toUpperCase());
            }
        }

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(16, 20, 16, 20));
        content.setBackground(Color.WHITE);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        legend.setOpaque(false);
        legend.add(legendSwatch("First", colorFor(SeatClass.FIRST)));
        legend.add(legendSwatch("Business", colorFor(SeatClass.BUSINESS)));
        legend.add(legendSwatch("Economy", colorFor(SeatClass.ECONOMY)));
        legend.add(legendSwatch("Taken", Color.LIGHT_GRAY));
        content.add(legend, BorderLayout.NORTH);

        JPanel grid = new JPanel();
        grid.setLayout(new BoxLayout(grid, BoxLayout.Y_AXIS));
        grid.setOpaque(false);
        List<Seat> seats = aircraft.getSeats();
        int seatsPerRow = aircraft.getSeatsPerRow();
        for (int i = 0; i < seats.size(); i += seatsPerRow) {
            JPanel rowPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 3));
            rowPanel.setOpaque(false);
            for (int j = i; j < Math.min(i + seatsPerRow, seats.size()); j++) {
                Seat seat = seats.get(j);
                rowPanel.add(seatButton(seat, taken.contains(seat.getLabel().toUpperCase())));
            }
            grid.add(rowPanel);
        }
        JScrollPane scrollPane = new JScrollPane(grid);
        scrollPane.setPreferredSize(new Dimension(520, 420));
        content.add(scrollPane, BorderLayout.CENTER);

        selectionLabel.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        JButton confirmButton = new JButton("Confirm");
        confirmButton.putClientProperty("JButton.buttonType", "roundRect");
        confirmButton.setBackground(Theme.PRIMARY);
        confirmButton.setForeground(Color.WHITE);
        confirmButton.addActionListener(e -> {
            if (selectedSeat != null) {
                confirmed = true;
                dispose();
            }
        });
        JButton cancelButton = new JButton("Cancel");
        cancelButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.addActionListener(e -> dispose());

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(selectionLabel, BorderLayout.WEST);
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(cancelButton);
        buttonRow.add(confirmButton);
        bottom.add(buttonRow, BorderLayout.EAST);
        content.add(bottom, BorderLayout.SOUTH);

        setContentPane(content);
        pack();
        setLocationRelativeTo(owner);
    }

    private JToggleButton seatButton(Seat seat, boolean taken) {
        JToggleButton button = new JToggleButton(seat.getLabel());
        button.setPreferredSize(new Dimension(52, 30));
        button.setFont(Theme.FONT_LABEL);
        button.setFocusPainted(false);
        if (taken) {
            button.setEnabled(false);
            button.setBackground(Color.LIGHT_GRAY);
        } else {
            button.setBackground(colorFor(seat.getSeatClass()));
            group.add(button);
            button.addActionListener(e -> {
                selectedSeat = seat;
                selectionLabel.setText(seat.getLabel() + " (" + seat.getSeatClass() + ")");
            });
        }
        return button;
    }

    private JPanel legendSwatch(String label, Color color) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        panel.setOpaque(false);
        JLabel swatch = new JLabel("  ");
        swatch.setOpaque(true);
        swatch.setBackground(color);
        swatch.setPreferredSize(new Dimension(16, 16));
        panel.add(swatch);
        panel.add(new JLabel(label));
        return panel;
    }

    private Color colorFor(SeatClass seatClass) {
        return switch (seatClass) {
            case FIRST -> Theme.ACCENT;
            case BUSINESS -> new Color(0xB7E4C7);
            case ECONOMY -> Color.WHITE;
        };
    }

    public Optional<Seat> getSelectedSeat() {
        return confirmed ? Optional.ofNullable(selectedSeat) : Optional.empty();
    }
}
