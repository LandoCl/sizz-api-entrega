package com.zigzag.sizz.catalog.service;

import com.zigzag.sizz.catalog.dto.VisitorTypeRequest;
import com.zigzag.sizz.catalog.dto.VisitorTypeResponse;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.VisitorTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class VisitorTypeService {

    private final VisitorTypeRepository visitorTypeRepository;

    public VisitorTypeService(VisitorTypeRepository visitorTypeRepository) {
        this.visitorTypeRepository = visitorTypeRepository;
    }

    @Transactional(readOnly = true)
    public List<VisitorTypeResponse> getAll() {
        return visitorTypeRepository.findByActiveTrue()
                .stream()
                .map(VisitorTypeResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public VisitorTypeResponse getById(UUID id) {
        return visitorTypeRepository.findById(id)
                .map(VisitorTypeResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("Visitor type not found"));
    }

    @Transactional
    public VisitorTypeResponse createVisitorType(VisitorTypeRequest request) {
        VisitorType visitorType = new VisitorType(
                request.code().toUpperCase(),
                request.name(),
                true
        );
        return VisitorTypeResponse.fromEntity(visitorTypeRepository.save(visitorType));
    }

    @Transactional
    public void deactivate(UUID id) {
        VisitorType visitorType = visitorTypeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Visitor type not found"));
        visitorType.updateVisitorType(false);
    }
}
