package com.zigzag.sizz.auth.repository;

import com.zigzag.sizz.auth.model.PasswordResetToken;
import com.zigzag.sizz.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {
    Optional<PasswordResetToken> findTopByUserAndCodeHashAndUsedFalseOrderByCreatedAtDesc(User user, String codeHash);
    List<PasswordResetToken> findByUserAndUsedFalse(User user);
}