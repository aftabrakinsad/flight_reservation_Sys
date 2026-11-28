package frs.data.dao;

import frs.business.domain.Customer;

import java.util.List;
import java.util.Optional;

public interface CustomerDAO {
    List<Customer> findAll();
    Optional<Customer> findById(int id);
    Optional<Customer> findByUserId(int userId);
    Customer insert(Integer userId, String fullName, String email, String phone, String address, String dateOfBirth);
    void update(Customer customer);
}
