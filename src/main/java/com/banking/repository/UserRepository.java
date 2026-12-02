package com.banking.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.banking.entity.User;
import com.banking.entity.Role;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Find user using email
    Optional<User> findByEmail(String email);

    // Check whether email already exists
    boolean existsByEmail(String email);

    // Check whether mobile number already exists
    boolean existsByMobileNumber(String mobileNumber);

    // Find users using role
    List<User> findByRole(Role role);

    // Find users by account status
    List<User> findByEnabled(boolean enabled);
}
