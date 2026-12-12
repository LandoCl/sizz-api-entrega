package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.admin.dto.AppRoleResponse;
import com.zigzag.sizz.admin.repository.AppRoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AppRoleService {
    private final AppRoleRepository appRoleRepository;

    public AppRoleService(AppRoleRepository appRoleRepository) {
        this.appRoleRepository = appRoleRepository;
    }

    @Transactional(readOnly = true)
    public List<AppRoleResponse> getAll() {
        return appRoleRepository.findByActiveTrue()
                .stream()
                .map(AppRoleResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public AppRoleResponse getByCode(String code) {
        return appRoleRepository.findByCode(code)
                .map(AppRoleResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("Rol no encontrado: " + code));
    }
}
