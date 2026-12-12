package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipApplicationFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipApplicationFileRepository extends JpaRepository<ScholarshipApplicationFile, UUID> {
    List<ScholarshipApplicationFile> findAllByApplicationId(UUID applicationId);
    List<ScholarshipApplicationFile> findAllByApplicationIdAndFieldKey(UUID applicationId, String fieldKey);
    Optional<ScholarshipApplicationFile> findByIdAndApplicationId(UUID id, UUID applicationId);
    boolean existsByApplicationIdAndFieldKey(UUID applicationId, String fieldKey);
    void deleteByApplicationIdAndFieldKey(UUID applicationId, String fieldKey);
}
