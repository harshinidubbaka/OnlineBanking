
package com.banking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.banking.entity.Beneficiary;

@Repository
public interface BeneficiaryRepository
        extends JpaRepository<Beneficiary, Long> {

    // Find all beneficiaries of a customer
    List<Beneficiary> findByUserId(Long userId);

    // Find beneficiary by ID
    Optional<Beneficiary> findById(Long id);

    // Find beneficiary by account number
    Optional<Beneficiary> findByAccountNumber(
            String accountNumber
    );

    // Check whether beneficiary already exists for a customer
    boolean existsByUserIdAndAccountNumber(
            Long userId,
            String accountNumber
    );

    // Delete beneficiary belonging to a particular customer
    void deleteByIdAndUserId(Long id, Long userId);
}
