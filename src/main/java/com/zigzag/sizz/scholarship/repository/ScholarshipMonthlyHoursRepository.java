package com.zigzag.sizz.scholarship.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.zigzag.sizz.scholarship.model.ScholarshipMonthlyHours;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScholarshipMonthlyHoursRepository extends JpaRepository<ScholarshipMonthlyHours, UUID> {
    Optional<ScholarshipMonthlyHours> findByGrantIdAndMonthNumber(UUID grantId, int monthNumber);
    List<ScholarshipMonthlyHours> findAllByGrantIdOrderByMonthNumber(UUID grantId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from ScholarshipMonthlyHours h where h.grant.id = :grantId and h.monthNumber = :monthNumber")
    Optional<ScholarshipMonthlyHours> findForUpdate(@Param("grantId") UUID grantId, @Param("monthNumber") int monthNumber);
}
