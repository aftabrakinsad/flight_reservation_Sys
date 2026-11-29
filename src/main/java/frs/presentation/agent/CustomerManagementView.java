package frs.presentation.agent;

import frs.business.control.CustomerController;
import frs.business.domain.Customer;
import frs.presentation.common.ObjectTableModel;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

/** Agent tab: list every customer, add/edit, and report the selected one (for "Book for Customer"). */
public class CustomerManagementView extends JPanel implements Refreshable {
    private final CustomerController customerController;
    private final ObjectTableModel<Customer> tableModel;
    private final JTable table;
    private final JButton editButton = new JButton("Edit customer");
    private final JButton bookForButton = new JButton("Book for this customer");
    private Consumer<Customer> onBookForCustomer = c -> {};

    public CustomerManagementView(CustomerController customerController) {
        this.customerController = customerController;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        LinkedHashMap<String, java.util.function.Function<Customer, Object>> columns = new LinkedHashMap<>();
        columns.put("Name", Customer::getFullName);
        columns.put("Email", Customer::getEmail);
        columns.put("Phone", Customer::getPhone);
        columns.put("Address", Customer::getAddress);
        columns.put("Loyalty points", Customer::getLoyaltyPoints);
        columns.put("Account", c -> c.getUserId() != null ? "Linked" : "Walk-in");
        tableModel = new ObjectTableModel<>(columns);
        table = new JTable(tableModel);
        table.setRowHeight(26);
        table.getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        table.setFont(Theme.FONT_LABEL);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());

        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton addButton = new JButton("Add customer");
        for (JButton b : List.of(addButton, editButton, bookForButton)) {
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusPainted(false);
        }
        editButton.setEnabled(false);
        bookForButton.setEnabled(false);
        addButton.addActionListener(e -> onAdd());
        editButton.addActionListener(e -> onEdit());
        bookForButton.addActionListener(e -> {
            Customer selected = selected();
            if (selected != null) onBookForCustomer.accept(selected);
        });
        buttons.add(addButton);
        buttons.add(editButton);
        buttons.add(bookForButton);
        add(buttons, BorderLayout.SOUTH);

        refresh();
    }

    public void setOnBookForCustomer(Consumer<Customer> listener) {
        this.onBookForCustomer = listener;
    }

    private Customer selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : tableModel.getRow(row);
    }

    private void updateButtonStates() {
        boolean selected = table.getSelectedRow() >= 0;
        editButton.setEnabled(selected);
        bookForButton.setEnabled(selected);
    }

    @Override
    public void refresh() {
        tableModel.setRows(customerController.findAll());
        updateButtonStates();
    }

    private void onAdd() {
        CustomerFormDialog dialog = new CustomerFormDialog(SwingUtilities.getWindowAncestor(this), null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            customerController.createWalkInProfile(dialog.getFullName(), dialog.getEmail(), dialog.getPhone(),
                    dialog.getAddress(), null);
            refresh();
        }
    }

    private void onEdit() {
        Customer selected = selected();
        if (selected == null) return;
        CustomerFormDialog dialog = new CustomerFormDialog(SwingUtilities.getWindowAncestor(this), selected);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            selected.setFullName(dialog.getFullName());
            selected.setEmail(dialog.getEmail());
            selected.setPhone(dialog.getPhone());
            selected.setAddress(dialog.getAddress());
            customerController.updateProfile(selected);
            refresh();
        }
    }
}
