package com.zigzag.sizz.auth.repository;

import com.zigzag.sizz.auth.model.VerificationCode;
import com.zigzag.sizz.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface VerificationCodeRepository extends JpaRepository<VerificationCode, UUID> {
    Optional<VerificationCode> findByUserAndCodeHash(User user, String codeHash);
    List<VerificationCode> findByUserAndUsedTrue(User user);
}
