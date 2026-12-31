package com.krit.urlshortener.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "urls")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShortUrl {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 30, unique = true)
    private String code;

    @Column(name = "long_url", nullable = false, length = 2048)
    private String longUrl;

    // The API key that created the link; null for links older than API keys
    @Column(name = "owner_id", updatable = false)
    private Long ownerId;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "disabled_at")
    private Instant disabledAt;

    // alias is null when we generate the code ourselves
    public static ShortUrl create(String longUrl, String alias, Instant expiresAt, Long ownerId) {
        ShortUrl url = new ShortUrl();
        url.longUrl = longUrl;
        url.code = alias;
        url.expiresAt = expiresAt;
        url.ownerId = ownerId;
        return url;
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Code is already set for url " + id);
        }
        this.code = code;
    }

    public boolean isOwnedBy(Long apiKeyId) {
        return ownerId != null && ownerId.equals(apiKeyId);
    }

    public boolean isActive(Instant now) {
        return disabledAt == null && (expiresAt == null || now.isBefore(expiresAt));
    }

    // Repeating the call keeps the first disabled time
    public void disable(Instant now) {
        if (disabledAt == null) {
            disabledAt = now;
        }
    }
}