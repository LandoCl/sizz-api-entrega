package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.common.UuidV7;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "time_slot")
public class TimeSlot {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "activity_id")
    private Activity activity;

    @Column(name = "slot_date", nullable = false)
    private LocalDate slotDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "max_capacity", nullable = false)
    private int maxCapacity;

    @Column(name = "capacity_override")
    private Integer capacityOverride;

    public void setCapacityOverride(Integer capacityOverride) {
        this.capacityOverride = capacityOverride;
    }

    @Column(name = "reserved_count", nullable = false)
    private int reservedCount;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TimeSlot() {
    }

    public TimeSlot(Activity activity, LocalTime startTime, LocalTime endTime, int maxCapacity, int reservedCount, String status, Instant createdAt, LocalDate slotDate) {
        this.id = UuidV7.generate();
        this.activity = activity;
        this.startTime = startTime;
        this.endTime = endTime;
        this.maxCapacity = maxCapacity;
        this.reservedCount = reservedCount;
        this.status = status != null ? status : "AVAILABLE";
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.slotDate = slotDate;
    }

    public UUID getId() {
        return id;
    }

    public Activity getActivity() {
        return activity;
    }

    public LocalDate getSlotDate() {
        return slotDate;
    }
    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public int getMaxCapacity() {
        return maxCapacity;
    }

    public int getReservedCount() {
        return reservedCount;
    }

    public int getSlotsLeft() {
        return Math.max(0, maxCapacity - reservedCount);
    }
    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean hasCapacity(int requested) {
        // Tarea 10: Usar long para evitar overflow al sumar
        return "AVAILABLE".equalsIgnoreCase(status) && ((long) reservedCount + requested <= maxCapacity);
    }

    public void reserve(int count) {
        this.reservedCount += count;
        if (this.reservedCount >= this.maxCapacity) {
            this.status = "FULL";
        }
    }

    public void release(int count) {
        this.reservedCount = Math.max(0, this.reservedCount - count);
        if (this.reservedCount < this.maxCapacity && !"CLOSED".equalsIgnoreCase(this.status)) {
            this.status = "AVAILABLE";
        }
    }

    public void setActivity(Activity activity) {
        this.activity = activity;
    }

    public void setSlotDate(LocalDate slotDate) {
        this.slotDate = slotDate;
    }
    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public void setMaxCapacity(int maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public void setReservedCount(int reservedCount) {
        this.reservedCount = reservedCount;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
