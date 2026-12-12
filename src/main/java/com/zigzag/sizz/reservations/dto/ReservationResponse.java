package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.RequesterType;
import com.zigzag.sizz.reservations.model.Reservation;
import com.zigzag.sizz.reservations.model.ReservationDetail;
import com.zigzag.sizz.reservations.model.ReservationStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        String folio,
        UUID timeSlotId,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        String activityName,
        UUID activityId,
        UUID responsibleUserId,
        String responsibleName,
        RequesterType requesterType,
        String contactName,
        String contactEmail,
        String contactPhone,
        String institution,
        int visitorCount,
        ReservationStatus status,
        String cancelReason,
        String notes,
        Boolean privacyAccepted,
        List<ReservationDetailResponse> details,
        Instant createdAt,
        Instant updatedAt,
        UUID formVersionId,
        String privacyNoticeVersion,
        Instant privacyAcceptedAt,
        Map<String, Object> answers
) {
    public static ReservationResponse fromEntity(Reservation reservation, List<ReservationDetail> details) {
        return fromEntity(reservation, details, null);
    }

    public static ReservationResponse fromEntity(Reservation reservation, List<ReservationDetail> details,
                                                 Map<String, Object> answers) {
        var timeSlot = reservation.getTimeSlot();
        var activity = reservation.getActivity();

        var responsible = reservation.getResponsibleUser();

        var detailResponses = details != null
                ? details.stream().map(ReservationDetailResponse::fromEntity).toList()
                : Collections.<ReservationDetailResponse>emptyList();

        return new ReservationResponse(
                reservation.getId(),
                reservation.getFolio(),
                timeSlot != null ? timeSlot.getId() : null,
                timeSlot != null ? timeSlot.getSlotDate() : null,
                timeSlot != null ? timeSlot.getStartTime() : null,
                timeSlot != null ? timeSlot.getEndTime() : null,
                activity != null ? activity.getName() : "Entrada general",
                activity != null ? activity.getId() : null,
                responsible != null ? responsible.getId() : null,
                responsible != null ? (responsible.getFirstName() + " " + responsible.getLastName()).strip() : null,
                reservation.getRequesterType(),
                reservation.getContactName(),
                reservation.getContactEmail(),
                reservation.getContactPhone(),
                reservation.getInstitution(),
                reservation.getVisitorCount() != null ? reservation.getVisitorCount() : 0,
                reservation.getStatus(),
                reservation.getCancelReason(),
                reservation.getNotes(),
                reservation.getPrivacyAccepted(),
                detailResponses,
                reservation.getCreatedAt(),
                reservation.getUpdatedAt(),
                reservation.getFormVersionId(),
                reservation.getPrivacyNoticeVersion(),
                reservation.getPrivacyAcceptedAt(),
                answers
        );
    }
}
