package com.zigzag.sizz.catalog.repository;

import com.zigzag.sizz.catalog.model.VisitorType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VisitorTypeRepository extends JpaRepository<VisitorType, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM VisitorType v WHERE v.id = :id")
    Optional<VisitorType> findByIdForUpdate(@Param("id") UUID id);

    List<VisitorType> findByActiveTrue();
}
