package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.reservations.model.ScheduleTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

@Repository
public interface ScheduleTemplateRepository extends JpaRepository<ScheduleTemplate, UUID> {
    List<ScheduleTemplate> findByActiveTrue();
    List<ScheduleTemplate> findByActivityAndActiveTrue(Activity activity);
    List<ScheduleTemplate> findByActivityIdAndActiveTrue(UUID activityId);
    List<ScheduleTemplate> findByDayOfWeekAndActiveTrue(Integer dayOfWeek);
    List<ScheduleTemplate> findByActivityIdAndDayOfWeekAndActiveTrue(UUID activityId, Integer dayOfWeek);

    boolean existsByActivityIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThan(
            UUID activityId, Integer dayOfWeek, java.time.LocalTime endTime, java.time.LocalTime startTime);

    boolean existsByActivityIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
            UUID activityId, Integer dayOfWeek, java.time.LocalTime endTime, java.time.LocalTime startTime, UUID excludedId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM ScheduleTemplate t WHERE t.id = :id")
    Optional<ScheduleTemplate> findByIdForUpdate(@Param("id") UUID id);
}
