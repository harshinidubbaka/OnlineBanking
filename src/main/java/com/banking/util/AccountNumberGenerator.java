package com.banking.util;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

@Component
public class AccountNumberGenerator {

    private final SecureRandom secureRandom = new SecureRandom();

    public String generateAccountNumber() {

        long number = secureRandom.nextLong(1_000_000_000_000L);

        return String.format("%012d", number);
    }
}