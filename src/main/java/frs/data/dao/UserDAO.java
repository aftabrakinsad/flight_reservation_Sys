package frs.data.dao;

import frs.business.domain.Role;
import frs.business.domain.User;

import java.util.Optional;

public interface UserDAO {
    Optional<User> findByUsername(String username);
    Optional<User> findById(int id);
    User insert(String username, String passwordHash, String salt, Role role, String fullName, String email);
    void updateContact(int userId, String fullName, String email);
}
