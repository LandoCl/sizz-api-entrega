package com.zigzag.sizz.reservations.repository;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.reservations.model.TimeSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TimeSlotRepository extends JpaRepository<TimeSlot, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TimeSlot t WHERE t.id = :id")
    Optional<TimeSlot> findByIdForUpdate(@Param("id") UUID id);

    List<TimeSlot> findByActivityIdAndSlotDateAndStatus(UUID activityId, LocalDate slotDate, String status);

    List<TimeSlot> findByActivityAndSlotDate(Activity activity, LocalDate slotDate);

    List<TimeSlot> findByActivityIdAndSlotDate(UUID activityId, LocalDate slotDate);

    List<TimeSlot> findBySlotDate(LocalDate slotDate);

    List<TimeSlot> findBySlotDateBetweenOrderBySlotDateAscStartTimeAsc(LocalDate fromDate, LocalDate toDate);

    List<TimeSlot> findByActivityIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(UUID activityId, LocalDate fromDate, LocalDate toDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TimeSlot t WHERE (t.activity.id = :activityId OR (t.activity IS NULL AND :activityId IS NULL)) AND t.slotDate BETWEEN :fromDate AND :toDate ORDER BY t.id")
    List<TimeSlot> findByActivityAndSlotDateBetweenForUpdate(@Param("activityId") UUID activityId,
                                                            @Param("fromDate") LocalDate fromDate,
                                                            @Param("toDate") LocalDate toDate);

    boolean existsByActivityIdAndSlotDateAndStartTime(UUID activityId, LocalDate slotDate, LocalTime startTime);
}
