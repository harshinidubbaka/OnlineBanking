package com.banking.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.banking.dto.BeneficiaryRequest;
import com.banking.dto.BeneficiaryResponse;
import com.banking.service.AuthService;
import com.banking.service.BeneficiaryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryService beneficiaryService;
    private final AuthService authService;

    public BeneficiaryController(BeneficiaryService beneficiaryService,
                                 AuthService authService) {
        this.beneficiaryService = beneficiaryService;
        this.authService = authService;
    }

    // Add beneficiary
    @PostMapping("/add")
    public ResponseEntity<BeneficiaryResponse> addBeneficiary(
            @Valid @RequestBody BeneficiaryRequest request,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        BeneficiaryResponse response =
                beneficiaryService.addBeneficiary(request, userId);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // View beneficiaries
    @GetMapping("/all")
    public ResponseEntity<List<BeneficiaryResponse>> getBeneficiaries(
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        return ResponseEntity.ok(beneficiaryService.getBeneficiaries(userId));
    }

    // Delete beneficiary
    @DeleteMapping("/{beneficiaryId}")
    public ResponseEntity<Map<String, String>> deleteBeneficiary(
            @PathVariable Long beneficiaryId,
            Authentication authentication) {

        Long userId = authService.getUserIdByEmail(authentication.getName());
        beneficiaryService.deleteBeneficiary(beneficiaryId, userId);

        return ResponseEntity.ok(
                Map.of("message", "Beneficiary deleted successfully"));
    }
}
