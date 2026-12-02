package com.banking.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banking.dto.AccountResponse;
import com.banking.entity.Account;
import com.banking.entity.User;
import com.banking.exception.BadRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.repository.AccountRepository;
import com.banking.repository.UserRepository;
import com.banking.util.AccountNumberGenerator;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final AccountNumberGenerator accountNumberGenerator;

    public AccountService(AccountRepository accountRepository,
                          UserRepository userRepository,
                          AccountNumberGenerator accountNumberGenerator) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.accountNumberGenerator = accountNumberGenerator;
    }

    // CREATE BANK ACCOUNT
    @Transactional
    public AccountResponse createAccount(Long userId, String accountType) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        Account.AccountType type;

        try {
            type = Account.AccountType.valueOf(
                    accountType.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException(
                    "Account type must be SAVINGS or CURRENT");
        }

        Account account = new Account();

        account.setAccountNumber(generateUniqueAccountNumber());
        account.setAccountType(type);
        account.setBalance(BigDecimal.ZERO);
        account.setIfscCode("OBMS0000001");
        account.setStatus(Account.AccountStatus.ACTIVE);
        account.setUser(user);

        Account savedAccount = accountRepository.save(account);

        return convertToResponse(savedAccount);
    }

    // GENERATE UNIQUE ACCOUNT NUMBER
    private String generateUniqueAccountNumber() {

        String accountNumber;

        do {
            accountNumber = accountNumberGenerator.generateAccountNumber();
        } while (accountRepository.existsByAccountNumber(accountNumber));

        return accountNumber;
    }

    // GET ALL ACCOUNTS OF A CUSTOMER
    @Transactional(readOnly = true)
    public List<AccountResponse> getMyAccounts(Long userId) {

        return accountRepository.findByUserId(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // GET ACCOUNT DETAILS
    @Transactional(readOnly = true)
    public AccountResponse getAccountDetails(Long accountId, Long userId) {

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Account not found"));

        if (!account.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You are not authorized to access this account");
        }

        return convertToResponse(account);
    }

    // GET ACCOUNT BALANCE
    @Transactional(readOnly = true)
    public BigDecimal getBalance(String accountNumber, Long userId) {

        Account account = accountRepository
                .findByAccountNumber(accountNumber)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Account not found"));

        if (!account.getUser().getId().equals(userId)) {
            throw new AccessDeniedException(
                    "You are not authorized to access this account");
        }

        return account.getBalance();
    }

    // CONVERT ENTITY INTO DTO
    public AccountResponse convertToResponse(Account account) {

        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getAccountType().name(),
                account.getBalance(),
                account.getIfscCode(),
                account.getStatus().name(),
                account.getCreatedAt()
        );
    }
}
