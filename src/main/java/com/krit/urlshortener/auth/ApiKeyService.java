package com.krit.urlshortener.auth;

import com.krit.urlshortener.dto.ApiKeyResponse;
import com.krit.urlshortener.entity.ApiKey;
import com.krit.urlshortener.exception.InvalidApiKeyException;
import com.krit.urlshortener.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ApiKeyService {

    private static final String PREFIX = "usk_";                   // easy to spot in a leaked file
    private static final int RANDOM_BYTES = 32;                    // 256 bits
    private static final Pattern FORMAT = Pattern.compile("usk_[0-9a-zA-Z_-]{43}");

    private final ApiKeyRepository repository;
    private final SecureRandom random = new SecureRandom();

    public ApiKeyResponse create(String name) {
        byte[] bytes = new byte[RANDOM_BYTES];
        random.nextBytes(bytes);
        String rawKey = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        ApiKey saved = repository.save(ApiKey.create(name, hash(rawKey)));
        return new ApiKeyResponse(saved.getId(), saved.getName(), rawKey);
    }

    // Returns the ID of the key's owner
    public Long authenticate(String rawKey) {
        // Wrong shape: reject without asking the database
        if (rawKey == null || !FORMAT.matcher(rawKey).matches()) {
            throw new InvalidApiKeyException();
        }
        return repository.findByKeyHash(hash(rawKey))
                .map(ApiKey::getId)
                .orElseThrow(InvalidApiKeyException::new);
    }

    // A fast hash is fine: a 256-bit random key can't be guessed the way a password can
    static String hash(String rawKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is part of every JDK", ex);
        }
    }
}
