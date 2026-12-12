package com.zigzag.sizz.reservations.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ReservationFormResponses {
    private ReservationFormResponses() {
    }

    public record Form(UUID id, String name, UUID activityId, boolean active,
                       Instant createdAt, Instant updatedAt,
                       List<ReservationFormRequests.Section> sections, List<Version> versions) {
    }

    public record Version(UUID id, UUID formId, int versionNumber, boolean published, Instant createdAt,
                          Instant publishedAt, List<ReservationFormRequests.Section> sections) {
    }

    public record Answers(UUID reservationId, UUID formVersionId, String privacyNoticeVersion,
                          Instant privacyAcceptedAt, java.util.Map<String, Object> answers) {
    }
}