package com.zigzag.sizz.admin.repository;

import com.zigzag.sizz.admin.model.AppRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppRoleRepository extends JpaRepository<AppRole, UUID> {
     List<AppRole> findByActiveTrue();
     Optional<AppRole> findByCode(String code);
}
