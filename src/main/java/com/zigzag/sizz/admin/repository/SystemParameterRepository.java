package com.zigzag.sizz.admin.repository;

import com.zigzag.sizz.admin.model.SystemParameter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SystemParameterRepository extends JpaRepository<SystemParameter, UUID> {
    Optional<SystemParameter> findByParamKey(String key);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT p FROM SystemParameter p WHERE p.paramKey = :key")
    Optional<SystemParameter> findByParamKeyForUpdate(@org.springframework.data.repository.query.Param("key") String key);
}
