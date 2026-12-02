package com.banking.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.banking.entity.Account;
import com.banking.entity.Account.AccountStatus;
import com.banking.entity.User;

import jakarta.persistence.LockModeType;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {

    // Find account using account number
    Optional<Account> findByAccountNumber(String accountNumber);

    // Find account with pessimistic write lock for balance-mutating operations
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.accountNumber = :accountNumber")
    Optional<Account> findByAccountNumberForUpdate(@Param("accountNumber") String accountNumber);

    // Check duplicate account number
    boolean existsByAccountNumber(String accountNumber);

    // Find all accounts belonging to a customer
    List<Account> findByUser(User user);

    // Find accounts using customer ID
    List<Account> findByUserId(Long userId);

    // Find accounts using status
    List<Account> findByStatus(AccountStatus status);

    // Find customer's active accounts
    List<Account> findByUserIdAndStatus(
            Long userId,
            AccountStatus status
    );

}
