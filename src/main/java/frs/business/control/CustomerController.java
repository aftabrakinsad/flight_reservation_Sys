package frs.business.control;

import frs.business.domain.Customer;
import frs.data.dao.CustomerDAO;

import java.util.List;
import java.util.Optional;

public class CustomerController {
    private final CustomerDAO customerDAO;

    public CustomerController(CustomerDAO customerDAO) {
        this.customerDAO = customerDAO;
    }

    public List<Customer> findAll() {
        return customerDAO.findAll();
    }

    public Optional<Customer> findById(int id) {
        return customerDAO.findById(id);
    }

    public Customer createWalkInProfile(String fullName, String email, String phone, String address, String dateOfBirth) {
        return customerDAO.insert(null, fullName, email, phone, address, dateOfBirth);
    }

    public Customer createLinkedProfile(int userId, String fullName, String email, String phone, String address, String dateOfBirth) {
        return customerDAO.insert(userId, fullName, email, phone, address, dateOfBirth);
    }

    public void updateProfile(Customer customer) {
        customerDAO.update(customer);
    }
}
