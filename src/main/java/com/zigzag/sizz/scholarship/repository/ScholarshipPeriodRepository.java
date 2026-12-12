package com.zigzag.sizz.scholarship.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.scholarship.model.ScholarshipPeriod;

public interface ScholarshipPeriodRepository extends JpaRepository<ScholarshipPeriod, UUID> {
    java.util.Optional<ScholarshipPeriod> findFirstByStartDateBeforeOrderByStartDateDesc(java.time.LocalDate date);
    boolean existsByNameIgnoreCase(String name);
}
