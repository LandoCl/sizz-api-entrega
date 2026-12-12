package com.zigzag.sizz.events.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.zigzag.sizz.events.model.FormField;

public interface FormFieldRepository extends JpaRepository<FormField, UUID> {

    //las que se muestran en el formulario
    List<FormField> findByFormIdAndActiveTrueOrderByFieldOrder(UUID formId);

    // todotas
    List<FormField> findByFormIdOrderByFieldOrder(UUID formId);
}