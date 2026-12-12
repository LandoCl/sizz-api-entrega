package com.zigzag.sizz.scholarship.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.scholarship.model.ScholarshipCategory;

public interface ScholarshipCategoryRepository extends JpaRepository<ScholarshipCategory, UUID> {
    boolean existsByCodeIgnoreCase(String code);
}
