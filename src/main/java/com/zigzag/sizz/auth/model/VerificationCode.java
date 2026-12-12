package com.zigzag.sizz.auth.model;

import com.zigzag.sizz.user.model.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

@Entity
@Table(name = "verification_code")
public class VerificationCode {
    @Id
    private UUID id;
    @Column(nullable = false, length = 320)
    private String email;
    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(nullable = false)
    private boolean used;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    protected VerificationCode() {}

    public VerificationCode(String email, String codeHash, Instant expiresAt) {
        this.id = UuidV7.generate();
        this.email = email;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.used = false;
        this.createdAt = Instant.now();
    }

    public VerificationCode(User user, String codeHash, Instant expiresAt) {
        this.id = UuidV7.generate();
        this.user = user;
        this.email = user.getEmail();
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.used = false;
        this.createdAt = Instant.now();
    }

    public boolean isValid(Instant now) {
        return !used&&expiresAt.isAfter(now);
    }
    public void markUsed(){
        this.used = true;
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getEmail() {
        return email;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public boolean isUsed() {
        return used;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
