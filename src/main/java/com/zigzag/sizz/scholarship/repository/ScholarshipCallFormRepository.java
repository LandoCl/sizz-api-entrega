package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.ScholarshipCallForm;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipCallFormRepository extends JpaRepository<ScholarshipCallForm, UUID> {
    List<ScholarshipCallForm> findAllByCallId(UUID callId);
    java.util.Optional<ScholarshipCallForm> findFirstByCallIdAndApplicationType(UUID callId, ApplicationType type);
    List<ScholarshipCallForm> findAllByCallIdAndApplicationTypeIsNull(UUID callId);
    boolean existsByCallIdAndApplicationType(UUID callId, ApplicationType type);
    boolean existsByCallIdAndFormVersionId(UUID callId, UUID versionId);
}
