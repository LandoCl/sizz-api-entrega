package com.zigzag.sizz.scholarship.repository;

import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ScholarshipDynamicForm;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScholarshipDynamicFormRepository extends JpaRepository<ScholarshipDynamicForm, UUID> {}
