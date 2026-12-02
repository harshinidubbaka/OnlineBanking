package com.banking.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.banking.dto.AccountResponse;
import com.banking.dto.CreateAccountRequest;
import com.banking.service.AccountService;
import com.banking.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final AuthService authService;

    public AccountController(AccountService accountService,
                             AuthService authService) {
        this.accountService = accountService;
        this.authService = authService;
    }

    // Create bank account
    @PostMapping("/create")
    public ResponseEntity<AccountResponse> createAccount(
            @Valid @RequestBody CreateAccountRequest request,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        AccountResponse response =
                accountService.createAccount(userId, request.getAccountType());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // View customer accounts
    @GetMapping("/my-accounts")
    public ResponseEntity<List<AccountResponse>> getMyAccounts(
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(accountService.getMyAccounts(userId));
    }

    // View account details
    @GetMapping("/{accountId}")
    public ResponseEntity<AccountResponse> getAccount(
            @PathVariable Long accountId,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(
                accountService.getAccountDetails(accountId, userId));
    }

    // Check account balance
    @GetMapping("/{accountId}/balance")
    public ResponseEntity<Map<String, Object>> getBalance(
            @PathVariable Long accountId,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        AccountResponse account =
                accountService.getAccountDetails(accountId, userId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("accountId", account.getId());
        response.put("accountNumber", account.getAccountNumber());
        response.put("balance", account.getBalance());

        return ResponseEntity.ok(response);
    }
}
