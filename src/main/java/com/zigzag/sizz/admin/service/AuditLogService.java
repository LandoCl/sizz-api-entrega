package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.admin.dto.AuditLogResponse;
import com.zigzag.sizz.admin.model.AuditLog;
import com.zigzag.sizz.admin.repository.AuditLogRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditLogService {
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditLogService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void log(User user, String action, String entity, UUID entityId, String detail, String sourceIp) {
        auditLogRepository.save(new AuditLog(user, action, entity, entityId, detail, sourceIp, Instant.now()));
    }

    @Transactional
    public void log(UUID userId, String action, String entity, UUID entityId, String detail, String sourceIp) {
        User user = userId != null ? userRepository.findById(userId).orElse(null) : null;
        log(user, action, entity, entityId, detail, sourceIp);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getLogs(Pageable pageable) {
        return auditLogRepository.findAll(pageable).map(AuditLogResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getLogsByEntity(String entity, Pageable pageable) {
        return auditLogRepository.findByEntity(entity, pageable).map(AuditLogResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getLogsByUser(UUID userId, Pageable pageable) {
        return auditLogRepository.findByUserId(userId, pageable).map(AuditLogResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getLogsByDateRange(Instant start, Instant end, Pageable pageable) {
        return auditLogRepository.findByCreatedAtBetween(start, end, pageable).map(AuditLogResponse::fromEntity);
    }
}
