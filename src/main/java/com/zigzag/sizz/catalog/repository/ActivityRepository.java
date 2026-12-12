package com.zigzag.sizz.catalog.repository;

import com.zigzag.sizz.catalog.model.Activity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.Optional;

import java.util.List;
import java.util.UUID;

public interface ActivityRepository extends JpaRepository<Activity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Activity a where a.id = ?1")
    Optional<Activity> findByIdForUpdate(UUID id);

    List<Activity> findByActiveTrue();

    List<Activity> findByActiveTrueOrderByCatalogOrderAscIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Activity a where a.active = true order by a.id")
    List<Activity> findActiveForUpdate();
}
