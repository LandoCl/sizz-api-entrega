package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipApplicationAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipApplicationAnswerRepository extends JpaRepository<ScholarshipApplicationAnswer, UUID> {
    List<ScholarshipApplicationAnswer> findAllByApplicationId(UUID applicationId);
    void deleteAllByApplicationId(UUID applicationId);
}
