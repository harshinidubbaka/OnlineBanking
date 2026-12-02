package com.banking.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.banking.dto.AmountTransactionRequest;
import com.banking.dto.TransactionResponse;
import com.banking.dto.TransferRequest;
import com.banking.exception.InsufficientBalanceException;
import com.banking.service.AuthService;
import com.banking.service.TransactionService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final AuthService authService;

    public TransactionController(TransactionService transactionService,
                                 AuthService authService) {
        this.transactionService = transactionService;
        this.authService = authService;
    }

    // Deposit money
    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(
            @Valid @RequestBody AmountTransactionRequest request,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(transactionService.deposit(
                request.getAccountNumber(),
                request.getAmount(),
                userId));
    }

    // Withdraw money
    // Withdraw money
    @PostMapping("/withdraw")
    public ResponseEntity<?> withdraw(
            @Valid @RequestBody AmountTransactionRequest request,
            Authentication authentication) {

        try {
            Long userId = authService.getUserIdByEmail(authentication.getName());
            TransactionResponse response = transactionService.withdraw(
                    request.getAccountNumber(),
                    request.getAmount(),
                    userId);
            return ResponseEntity.ok(response);
        } catch (InsufficientBalanceException ex) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", "Insufficient money"));
        }
    }

    // Transfer money
    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(
            @Valid @RequestBody TransferRequest request,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(transactionService.transfer(request, userId));
    }

    // View transaction history
    @GetMapping("/history")
    public ResponseEntity<List<TransactionResponse>> getTransactionHistory(
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(transactionService.getTransactionHistory(userId));
    }

    // View transaction details by ID
    @GetMapping("/{transactionId}")
    public ResponseEntity<TransactionResponse> getTransaction(
            @PathVariable Long transactionId,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(
                transactionService.getTransactionById(transactionId, userId));
    }

    // View transaction details by reference number
    @GetMapping("/reference/{referenceNumber}")
    public ResponseEntity<TransactionResponse> getTransactionByReference(
            @PathVariable String referenceNumber,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(
                transactionService.getTransaction(referenceNumber, userId));
    }
}
