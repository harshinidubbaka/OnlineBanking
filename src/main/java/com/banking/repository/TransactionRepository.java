
package com.banking.repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.banking.entity.Transaction;
import com.banking.entity.Transaction.TransactionType;
import com.banking.entity.Transaction.TransactionStatus;
import com.banking.entity.Account;

@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, Long> {

    // Find transaction using reference number
    Optional<Transaction> findByReferenceNumber(
            String referenceNumber
    );

    // Find transactions for source account
    List<Transaction> findBySourceAccount(Account account);

    // Find transactions for destination account
    List<Transaction> findByDestinationAccount(Account account);

    // Find transactions by type
    List<Transaction> findByTransactionType(
            TransactionType transactionType
    );

    // Find transactions by status
    List<Transaction> findByStatus(
            TransactionStatus status
    );

    // Find transactions within a date range
    List<Transaction> findByTransactionDateBetween(
            LocalDateTime startDate,
            LocalDateTime endDate
    );

    // Find transactions for an account in descending date order
    List<Transaction>
    findBySourceAccountOrDestinationAccountOrderByTransactionDateDesc(
            Account sourceAccount,
            Account destinationAccount
    );

    // Prevent duplicate transaction references
    boolean existsByReferenceNumber(String referenceNumber);
}
