package com.banking.service;

import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.banking.dto.BeneficiaryRequest;
import com.banking.dto.BeneficiaryResponse;
import com.banking.entity.Beneficiary;
import com.banking.entity.User;
import com.banking.exception.BadRequestException;
import com.banking.exception.ResourceNotFoundException;
import com.banking.repository.BeneficiaryRepository;
import com.banking.repository.UserRepository;

@Service
public class BeneficiaryService {

    private final BeneficiaryRepository beneficiaryRepository;
    private final UserRepository userRepository;

    public BeneficiaryService(BeneficiaryRepository beneficiaryRepository,
                              UserRepository userRepository) {
        this.beneficiaryRepository = beneficiaryRepository;
        this.userRepository = userRepository;
    }

    // ADD BENEFICIARY
    @Transactional
    public BeneficiaryResponse addBeneficiary(BeneficiaryRequest request, Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (beneficiaryRepository.existsByUserIdAndAccountNumber(
                userId, request.getAccountNumber().trim())) {
            throw new BadRequestException("Beneficiary with this account number already exists");
        }

        Beneficiary beneficiary = new Beneficiary();
        beneficiary.setBeneficiaryName(request.getBeneficiaryName().trim());
        beneficiary.setAccountNumber(request.getAccountNumber().trim());
        beneficiary.setIfscCode(request.getIfscCode().trim().toUpperCase());
        beneficiary.setBankName(request.getBankName() != null ? request.getBankName().trim() : null);
        beneficiary.setUser(user);

        Beneficiary saved = beneficiaryRepository.save(beneficiary);
        return convertToResponse(saved);
    }

    // GET ALL BENEFICIARIES OF A CUSTOMER
    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> getBeneficiaries(Long userId) {
        return beneficiaryRepository.findByUserId(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // DELETE BENEFICIARY
    @Transactional
    public void deleteBeneficiary(Long beneficiaryId, Long userId) {

        Beneficiary beneficiary = beneficiaryRepository.findById(beneficiaryId)
                .orElseThrow(() -> new ResourceNotFoundException("Beneficiary not found"));

        if (!beneficiary.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You are not authorized to delete this beneficiary");
        }

        beneficiaryRepository.delete(beneficiary);
    }

    private BeneficiaryResponse convertToResponse(Beneficiary beneficiary) {
        return new BeneficiaryResponse(
                beneficiary.getId(),
                beneficiary.getBeneficiaryName(),
                beneficiary.getAccountNumber(),
                beneficiary.getIfscCode(),
                beneficiary.getBankName(),
                beneficiary.getCreatedAt()
        );
    }
}
