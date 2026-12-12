package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.RequesterType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ReservationRequest(
        @NotNull UUID timeSlotId,
        @NotBlank @Size(max = 200) String contactName,
        @NotBlank @Email @Size(max = 320) String contactEmail,
        @Size(max = 20) String contactPhone,
        @Size(max = 200) String institution,
        @NotNull RequesterType requesterType,
        @Positive int visitorCount,
        @Size(max = 1000) String notes,
        @NotNull @AssertTrue(message = "Debes aceptar el aviso de privacidad") Boolean privacyAccepted,
        // Tarea 14: @NotNull en cada elemento para rechazar details: [null]
        @Valid List<@NotNull DetailRequest> details,
        UUID formVersionId,
        @Size(max = 1500) Map<String, Object> answers,
        UUID privacyNoticeVersion
) {
    public ReservationRequest(UUID timeSlotId, String contactName, String contactEmail, String contactPhone,
                              String institution, RequesterType requesterType, int visitorCount, String notes,
                              Boolean privacyAccepted, List<DetailRequest> details) {
        this(timeSlotId, contactName, contactEmail, contactPhone, institution, requesterType, visitorCount,
                notes, privacyAccepted, details, null, null, null);
    }

    public ReservationRequest(UUID timeSlotId, String contactName, String contactEmail, String contactPhone,
                              String institution, RequesterType requesterType, int visitorCount, String notes,
                              Boolean privacyAccepted, List<DetailRequest> details, UUID formVersionId,
                              Map<String, Object> answers) {
        this(timeSlotId, contactName, contactEmail, contactPhone, institution, requesterType, visitorCount,
                notes, privacyAccepted, details, formVersionId, answers, null);
    }
}
