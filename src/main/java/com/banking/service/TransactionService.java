package com.banking.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banking.dto.TransactionResponse;
import com.banking.dto.TransferRequest;
import com.banking.entity.Account;
import com.banking.entity.Transaction;
import com.banking.exception.BadRequestException;
import com.banking.exception.InsufficientBalanceException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import com.banking.util.TransactionReferenceGenerator;

@Service
public class TransactionService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionReferenceGenerator transactionReferenceGenerator;

    public TransactionService(AccountRepository accountRepository,
                              TransactionRepository transactionRepository,
                              TransactionReferenceGenerator transactionReferenceGenerator) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.transactionReferenceGenerator = transactionReferenceGenerator;
    }

    // DEPOSIT MONEY
    @Transactional
    public TransactionResponse deposit(String accountNumber,
                                       BigDecimal amount,
                                       Long userId) {

        validateAmount(amount);

        Account account = getLockedAccount(accountNumber);

        validateOwnership(account, userId);
        validateActiveAccount(account);

        account.setBalance(account.getBalance().add(amount));

        Transaction transaction = new Transaction();

        transaction.setReferenceNumber(generateUniqueReferenceNumber());
        transaction.setTransactionType(
                Transaction.TransactionType.DEPOSIT);
        transaction.setAmount(amount);
        transaction.setDescription("Money deposited");
        transaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        transaction.setDestinationAccount(account);

        accountRepository.save(account);

        Transaction saved = transactionRepository.save(transaction);

        return convertToResponse(saved);
    }

    // WITHDRAW MONEY
    @Transactional
    public TransactionResponse withdraw(String accountNumber,
                                        BigDecimal amount,
                                        Long userId) {

        validateAmount(amount);

        Account account = getLockedAccount(accountNumber);

        validateOwnership(account, userId);
        validateActiveAccount(account);

        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }

        account.setBalance(account.getBalance().subtract(amount));

        Transaction transaction = new Transaction();

        transaction.setReferenceNumber(generateUniqueReferenceNumber());
        transaction.setTransactionType(
                Transaction.TransactionType.WITHDRAWAL);
        transaction.setAmount(amount);
        transaction.setDescription("Money withdrawn");
        transaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        transaction.setSourceAccount(account);

        accountRepository.save(account);

        Transaction saved = transactionRepository.save(transaction);

        return convertToResponse(saved);
    }

    // TRANSFER MONEY
    @Transactional
    public TransactionResponse transfer(TransferRequest request,
                                        Long userId) {

        validateAmount(request.getAmount());

        String fromNumber = request.getFromAccountNumber();
        String toNumber = request.getToAccountNumber();

        if (fromNumber.equals(toNumber)) {
            throw new BadRequestException(
                    "Source and destination accounts cannot be the same");
        }

        // Lock accounts in a consistent order to reduce deadlock risk.
        Account first;
        Account second;

        if (fromNumber.compareTo(toNumber) < 0) {
            first = getLockedAccount(fromNumber);
            second = getLockedAccount(toNumber);
        } else {
            first = getLockedAccount(toNumber);
            second = getLockedAccount(fromNumber);
        }

        Account sourceAccount =
                first.getAccountNumber().equals(fromNumber) ? first : second;

        Account destinationAccount =
                first.getAccountNumber().equals(toNumber) ? first : second;

        validateOwnership(sourceAccount, userId);
        validateActiveAccount(sourceAccount);
        validateActiveAccount(destinationAccount);

        if (sourceAccount.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance");
        }

        // Deduct money from source account
        sourceAccount.setBalance(
                sourceAccount.getBalance().subtract(request.getAmount()));

        // Add money to destination account
        destinationAccount.setBalance(
                destinationAccount.getBalance().add(request.getAmount()));

        accountRepository.save(sourceAccount);
        accountRepository.save(destinationAccount);

        Transaction transaction = new Transaction();

        transaction.setReferenceNumber(generateUniqueReferenceNumber());
        transaction.setTransactionType(
                Transaction.TransactionType.TRANSFER);
        transaction.setAmount(request.getAmount());
        transaction.setDescription(request.getDescription());
        transaction.setStatus(Transaction.TransactionStatus.SUCCESS);
        transaction.setSourceAccount(sourceAccount);
        transaction.setDestinationAccount(destinationAccount);

        Transaction saved = transactionRepository.save(transaction);

        return convertToResponse(saved);
    }

    // GET CUSTOMER TRANSACTION HISTORY
    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactionHistory(Long userId) {

        List<Account> accounts = accountRepository.findByUserId(userId);
        Map<Long, Transaction> uniqueById = new LinkedHashMap<>();

        for (Account account : accounts) {
            List<Transaction> accountTransactions = transactionRepository
                    .findBySourceAccountOrDestinationAccountOrderByTransactionDateDesc(
                            account, account);
            for (Transaction txn : accountTransactions) {
                uniqueById.putIfAbsent(txn.getId(), txn);
            }
        }

        return uniqueById.values().stream()
                .sorted(Comparator.comparing(Transaction::getTransactionDate).reversed())
                .map(this::convertToResponse)
                .toList();
    }

    // GET TRANSACTION BY ID
    @Transactional(readOnly = true)
    public TransactionResponse getTransactionById(Long transactionId,
                                                  Long userId) {

        Transaction transaction = transactionRepository
                .findById(transactionId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Transaction not found"));

        validateTransactionViewer(transaction, userId);

        return convertToResponse(transaction);
    }

    // GET TRANSACTION BY REFERENCE NUMBER
    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(String referenceNumber,
                                              Long userId) {

        Transaction transaction = transactionRepository
                .findByReferenceNumber(referenceNumber)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Transaction not found"));

        validateTransactionViewer(transaction, userId);

        return convertToResponse(transaction);
    }

    private void validateTransactionViewer(Transaction transaction, Long userId) {
        boolean isOwner =
                (transaction.getSourceAccount() != null &&
                 transaction.getSourceAccount().getUser().getId().equals(userId))
                ||
                (transaction.getDestinationAccount() != null &&
                 transaction.getDestinationAccount().getUser().getId().equals(userId));

        if (!isOwner) {
            throw new AccessDeniedException(
                    "You are not authorized to view this transaction");
        }
    }

    // GET ACCOUNT WITH DATABASE LOCK
    private Account getLockedAccount(String accountNumber) {

        return accountRepository.findByAccountNumberForUpdate(accountNumber)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Account not found: " + accountNumber));
    }

    // VALIDATE MONEY AMOUNT
    private void validateAmount(BigDecimal amount) {

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException(
                    "Amount must be greater than zero");
        }

        if (amount.scale() > 2) {
            throw new BadRequestException(
                    "Amount cannot have more than two decimal places");
        }
    }

    // CHECK ACCOUNT OWNERSHIP
    private void validateOwnership(Account account, Long userId) {

        if (!account.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You are not authorized to use this account");
        }
    }

    // CHECK ACCOUNT STATUS
    private void validateActiveAccount(Account account) {

        if (account.getStatus() != Account.AccountStatus.ACTIVE) {
            throw new BadRequestException(
                    "Account is not active");
        }
    }

    // GENERATE UNIQUE TRANSACTION REFERENCE
    private String generateUniqueReferenceNumber() {

        String reference;

        do {
            reference = transactionReferenceGenerator.generateReferenceNumber();
        } while (transactionRepository.existsByReferenceNumber(reference));

        return reference;
    }

    // CONVERT TRANSACTION ENTITY INTO DTO
    public TransactionResponse convertToResponse(Transaction transaction) {

        String sourceAccountNumber = null;
        String destinationAccountNumber = null;

        if (transaction.getSourceAccount() != null) {
            sourceAccountNumber =
                    transaction.getSourceAccount().getAccountNumber();
        }

        if (transaction.getDestinationAccount() != null) {
            destinationAccountNumber =
                    transaction.getDestinationAccount().getAccountNumber();
        }

        return new TransactionResponse(
                transaction.getId(),
                transaction.getReferenceNumber(),
                transaction.getTransactionType().name(),
                transaction.getAmount(),
                transaction.getDescription(),
                transaction.getStatus().name(),
                transaction.getTransactionDate(),
                sourceAccountNumber,
                destinationAccountNumber
        );
    }
}
