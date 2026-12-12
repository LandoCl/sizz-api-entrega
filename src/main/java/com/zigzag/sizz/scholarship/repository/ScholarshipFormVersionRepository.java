package com.zigzag.sizz.scholarship.repository;

import java.util.Optional;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipFormVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipFormVersionRepository extends JpaRepository<ScholarshipFormVersion, UUID> {
    Optional<ScholarshipFormVersion> findFirstByFormIdOrderByVersionNumberDesc(UUID formId);
}
