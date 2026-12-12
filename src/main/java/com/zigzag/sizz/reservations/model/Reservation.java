package com.zigzag.sizz.reservations.model;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.user.model.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reservation")
public class Reservation {

    @Id
    private UUID id;

    @Column(name = "folio", nullable = false, unique = true, length = 25)
    private String folio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "time_slot_id", nullable = false)
    private TimeSlot timeSlot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "activity_id")
    private Activity activity;

    public Activity getActivity() {
        return activity != null ? activity : timeSlot == null ? null : timeSlot.getActivity();
    }

    public void setActivity(Activity activity) {
        this.activity = activity;
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "requester_type", nullable = false, length = 20)
    private RequesterType requesterType;

    @Column(name = "contact_name", nullable = false, length = 200)
    private String contactName;

    @Column(name = "contact_email", nullable = false, length = 320)
    private String contactEmail;

    @Column(name = "contact_phone", length = 20)
    private String contactPhone;

    @Column(name = "institution", length = 200)
    private String institution;

    @Column(name = "visitor_count", nullable = false)
    private Integer visitorCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ReservationStatus status;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "privacy_accepted", nullable = false)
    private Boolean privacyAccepted;

    @Column(name = "privacy_notice_version", length = 100)
    private String privacyNoticeVersion;

    @Column(name = "privacy_accepted_at")
    private Instant privacyAcceptedAt;

    @Column(name = "form_version_id")
    private UUID formVersionId;

    @Column(name = "answers_json", columnDefinition = "text")
    private String answersJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "responsible_user_id")
    private User responsibleUser;

    public User getResponsibleUser() {
        return responsibleUser;
    }

    public void assignResponsible(User user) {
        this.responsibleUser = user;
        this.updatedAt = Instant.now();
    }

    @Column(name = "discount_letter_number", length = 100)
    private String discountLetterNumber;

    @Column(name = "discount_percentage")
    private Integer discountPercentage;

    @Column(name = "discount_reason", length = 500)
    private String discountReason;

    public String getDiscountLetterNumber() { return discountLetterNumber; }
    public Integer getDiscountPercentage() { return discountPercentage; }
    public String getDiscountReason() { return discountReason; }

    public void authorizeLetterDiscount(String letterNumber, int percentage, String reason) {
        this.discountLetterNumber = letterNumber;
        this.discountPercentage = percentage;
        this.discountReason = reason;
        this.updatedAt = Instant.now();
    }

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Reservation() {
    }

    public Reservation(String folio, TimeSlot timeSlot, RequesterType requesterType,
                       String contactName, String contactEmail, String contactPhone,
                       String institution, Integer visitorCount, ReservationStatus status,
                       String cancelReason, String notes, Boolean privacyAccepted,
                       User createdBy, Instant createdAt, Instant updatedAt) {
        this.id = UuidV7.generate();
        this.folio = folio;
        this.timeSlot = timeSlot;
        this.requesterType = requesterType != null ? requesterType : RequesterType.INDIVIDUAL;
        this.contactName = contactName;
        this.contactEmail = contactEmail;
        this.contactPhone = contactPhone;
        this.institution = institution;
        this.visitorCount = visitorCount;
        this.status = status != null ? status : ReservationStatus.PENDING;
        this.cancelReason = cancelReason;
        this.notes = notes;
        this.privacyAccepted = privacyAccepted != null ? privacyAccepted : false;
        this.createdBy = createdBy;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.updatedAt = updatedAt != null ? updatedAt : Instant.now();
    }

    public void recordPrivacyConsent(String noticeVersion, Instant acceptedAt) {
        this.privacyAccepted = true;
        this.privacyNoticeVersion = noticeVersion;
        this.privacyAcceptedAt = acceptedAt;
    }

    public void setFormAnswers(UUID formVersionId, String answersJson) {
        this.formVersionId = formVersionId;
        this.answersJson = answersJson;
    }

    public UUID getId() {
        return id;
    }

    public String getFolio() {
        return folio;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public RequesterType getRequesterType() {
        return requesterType;
    }

    public String getContactName() {
        return contactName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public String getInstitution() {
        return institution;
    }

    public Integer getVisitorCount() {
        return visitorCount;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public String getNotes() {
        return notes;
    }

    public Boolean getPrivacyAccepted() {
        return privacyAccepted;
    }

    public String getPrivacyNoticeVersion() {
        return privacyNoticeVersion;
    }

    public Instant getPrivacyAcceptedAt() {
        return privacyAcceptedAt;
    }

    public UUID getFormVersionId() {
        return formVersionId;
    }

    public String getAnswersJson() {
        return answersJson;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setFolio(String folio) {
        this.folio = folio;
    }

    public void setTimeSlot(TimeSlot timeSlot) {
        this.timeSlot = timeSlot;
        this.updatedAt = Instant.now();
    }

    public void setRequesterType(RequesterType requesterType) {
        this.requesterType = requesterType;
    }

    public void setContactName(String contactName) {
        this.contactName = contactName;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public void setInstitution(String institution) {
        this.institution = institution;
    }

    public void setVisitorCount(Integer visitorCount) {
        this.visitorCount = visitorCount;
    }

    public void setStatus(ReservationStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public void updateContact(String contactName, String contactEmail, String contactPhone, String institution, String notes) {
        if (contactName != null) this.contactName = contactName;
        if (contactEmail != null) this.contactEmail = contactEmail;
        if (contactPhone != null) this.contactPhone = contactPhone;
        if (institution != null) this.institution = institution;
        if (notes != null) this.notes = notes;
        this.updatedAt = Instant.now();
    }

    public void updateVisitorCount(int visitorCount) {
        this.visitorCount = visitorCount;
        this.updatedAt = Instant.now();
    }

    public void setPrivacyAccepted(Boolean privacyAccepted) {
        this.privacyAccepted = privacyAccepted;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
