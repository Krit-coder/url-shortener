package com.krit.urlshortener.service;

import org.springframework.stereotype.Component;

import java.math.BigInteger;

@Component
public class ShortCodeGenerator {

    static final int CODE_LENGTH = 7;
    static final long CAPACITY = 3_521_614_606_208L;          // 62^7

    private static final String ALPHABET =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int BASE = ALPHABET.length();

    private static final BigInteger MODULUS = BigInteger.valueOf(CAPACITY);
    // Prime, shares no factor with 62^7, so two IDs never give the same result
    private static final BigInteger MULTIPLIER = BigInteger.valueOf(2_176_477_521_763L);

    public String generate(long id) {
        if (id < 1 || id >= CAPACITY) {
            throw new IllegalArgumentException("id out of range: " + id);
        }
        return encode(scramble(id));
    }

    // Spreads neighbouring IDs apart: 1, 2, 3 don't give similar codes
    private long scramble(long id) {
        return BigInteger.valueOf(id).multiply(MULTIPLIER).mod(MODULUS).longValueExact();
    }

    // Base 10 to base 62, filled from the right, always 7 characters
    private String encode(long value) {
        char[] code = new char[CODE_LENGTH];
        for (int i = CODE_LENGTH - 1; i >= 0; i--) {
            code[i] = ALPHABET.charAt((int) (value % BASE));
            value /= BASE;
        }
        return new String(code);
    }
}