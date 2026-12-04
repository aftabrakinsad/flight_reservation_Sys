package frs.presentation.admin;

import frs.business.domain.Airport;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/** Form for adding a route: pick an origin and a destination from the existing airports. */
public class RouteFormDialog extends JDialog {
    private final JComboBox<Airport> originBox;
    private final JComboBox<Airport> destinationBox;
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved = false;
    private Airport origin;
    private Airport destination;

    public RouteFormDialog(Window owner, List<Airport> airports) {
        super(owner, "Add Route", ModalityType.APPLICATION_MODAL);
        originBox = new JComboBox<>(airports.toArray(new Airport[0]));
        destinationBox = new JComboBox<>(airports.toArray(new Airport[0]));
        if (airports.size() > 1) {
            destinationBox.setSelectedIndex(1);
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
        form.add(new JLabel("Origin:"), gbc);
        gbc.gridx = 1;
        form.add(originBox, gbc);
        gbc.gridy = 1; gbc.gridx = 0;
        form.add(new JLabel("Destination:"), gbc);
        gbc.gridx = 1;
        form.add(destinationBox, gbc);
        content.add(form, BorderLayout.CENTER);

        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);

        JButton saveButton = new JButton("Add route");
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
        setMinimumSize(new Dimension(360, 200));
        setLocationRelativeTo(owner);
    }

    private void onSave() {
        Airport from = (Airport) originBox.getSelectedItem();
        Airport to = (Airport) destinationBox.getSelectedItem();
        if (from == null || to == null) {
            errorLabel.setText("Choose both airports.");
            return;
        }
        if (from.getCode().equals(to.getCode())) {
            errorLabel.setText("Origin and destination must be different.");
            return;
        }
        origin = from;
        destination = to;
        saved = true;
        dispose();
    }

    public boolean isSaved() { return saved; }
    public Airport getOrigin() { return origin; }
    public Airport getDestination() { return destination; }
}
