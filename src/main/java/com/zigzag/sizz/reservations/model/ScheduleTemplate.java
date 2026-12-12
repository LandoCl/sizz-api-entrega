package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.common.UuidV7;
import jakarta.persistence.*;

import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "schedule_template")
public class ScheduleTemplate {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "activity_id")
    private Activity activity;

    @Column(name = "day_of_week", nullable = false)
    private Integer dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity;

    @Column(name = "active", nullable = false)
    private Boolean active;

    protected ScheduleTemplate() {
    }

    public ScheduleTemplate(Activity activity, Integer dayOfWeek, LocalTime startTime, LocalTime endTime, Integer maxCapacity, Boolean active) {
        this.id = UuidV7.generate();
        this.activity = activity;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.maxCapacity = maxCapacity;
        this.active = active != null ? active : true;
    }

    public UUID getId() {
        return id;
    }

    public Activity getActivity() {
        return activity;
    }

    public Integer getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public Integer getMaxCapacity() {
        return maxCapacity;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActivity(Activity activity) {
        this.activity = activity;
    }

    public void setDayOfWeek(Integer dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public void setMaxCapacity(Integer maxCapacity) {
        this.maxCapacity = maxCapacity;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }
}
