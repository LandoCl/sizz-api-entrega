package com.zigzag.sizz.scholarship.repository;

import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipExamAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipExamAnswerRepository extends JpaRepository<ScholarshipExamAnswer, UUID> {}
