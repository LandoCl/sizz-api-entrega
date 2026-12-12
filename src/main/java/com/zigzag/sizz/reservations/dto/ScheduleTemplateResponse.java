package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.ScheduleTemplate;

import java.time.LocalTime;
import java.util.UUID;

public record ScheduleTemplateResponse(
        UUID id,
        UUID activityId,
        String activityName,
        Integer dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        Integer maxCapacity,
        Boolean active
) {
    public static ScheduleTemplateResponse fromEntity(ScheduleTemplate template) {
        return new ScheduleTemplateResponse(
                template.getId(),
                template.getActivity() != null ? template.getActivity().getId() : null,
                template.getActivity() != null ? template.getActivity().getName() : null,
                template.getDayOfWeek(),
                template.getStartTime(),
                template.getEndTime(),
                template.getMaxCapacity(),
                template.getActive()
        );
    }
}
