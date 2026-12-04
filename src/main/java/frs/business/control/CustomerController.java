package frs.business.control;

import frs.business.domain.Customer;
import frs.data.dao.CustomerDAO;
import frs.data.dao.UserDAO;
import frs.data.db.TransactionManager;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class CustomerController {
    private final CustomerDAO customerDAO;
    private final UserDAO userDAO;

    public CustomerController(CustomerDAO customerDAO, UserDAO userDAO) {
        this.customerDAO = customerDAO;
        this.userDAO = userDAO;
    }

    public List<Customer> findAll() {
        AccessControl.requireStaff();
        return customerDAO.findAll();
    }

    public Optional<Customer> findById(int id) {
        AccessControl.requireCustomerAccess(id);
        return customerDAO.findById(id);
    }

    public Customer createWalkInProfile(String fullName, String email, String phone, String address, String dateOfBirth) {
        AccessControl.requireStaff();
        return customerDAO.insert(null, fullName, email, phone, address, dateOfBirth);
    }

    public Customer createLinkedProfile(int userId, String fullName, String email, String phone, String address, String dateOfBirth) {
        AccessControl.requireStaff();
        return customerDAO.insert(userId, fullName, email, phone, address, dateOfBirth);
    }

    /** Keep linked account contact details consistent with the customer profile. */
    public void updateProfile(Customer customer) {
        AccessControl.requireCustomerAccess(customer.getId());
        TransactionManager.inTransaction(() -> {
            Customer stored = customerDAO.findById(customer.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Customer not found."));
            if (!Objects.equals(stored.getUserId(), customer.getUserId())) {
                throw new IllegalArgumentException("A profile edit cannot change the linked account.");
            }
            customerDAO.update(customer);
            if (stored.getUserId() != null) {
                userDAO.updateContact(stored.getUserId(), customer.getFullName(), customer.getEmail());
            }
        });
    }
}
