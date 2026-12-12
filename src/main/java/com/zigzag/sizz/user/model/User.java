package com.zigzag.sizz.user.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.common.UuidV7;

import jakarta.persistence.*;

@Entity
@Table(name = "app_user")
public class User {

	@Id
	private UUID id;

	@Column(nullable = false, unique = true, length = 320)
	private String email;

	@Column(nullable = false, length = 100)
	private String firstName;

	@Column(nullable = false, length = 100)
	private String lastName;

	@Column(name = "password_hash", nullable = false)
	private String passwordHash;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 50)
	private Role role;

	@Column(name = "k40_user_id", unique = true, length = 20)
	private String k40UserId;

	@Column(name = "is_active", nullable = false)
	private boolean isActive;

	@Column(name = "is_admin_deactivated", nullable = false)
	private boolean isAdminDeactivated = false;

	// Relaciones cascade para que H2 en tests pueda borrar usuarios sin Flyway
	@OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE, orphanRemoval = true)
	private List<com.zigzag.sizz.auth.model.VerificationCode> verificationCodes = new ArrayList<>();

	@OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE, orphanRemoval = true)
	private List<com.zigzag.sizz.auth.model.RefreshToken> refreshTokens = new ArrayList<>();

	@OneToMany(mappedBy = "user", cascade = CascadeType.REMOVE, orphanRemoval = true)
	private List<com.zigzag.sizz.auth.model.PasswordResetToken> passwordResetTokens = new ArrayList<>();

	protected User() {
	}

	public User(String email, String firstName, String lastName, String passwordHash, Role role, Instant createdAt) {
		this.id = UuidV7.generate();
		this.email = email;
		this.firstName = firstName;
		this.lastName = lastName;
		this.passwordHash = passwordHash;
		this.role = role != null ? role : Role.USER;
		this.createdAt = createdAt;
		this.isActive = false;
	}

	public UUID getId() {
		return id;
	}

	public String getEmail() {
		return email;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public String getFirstName() { return firstName; }

	public String getLastName() { return lastName; }

	public Instant getCreatedAt() { return createdAt; }

	public boolean isActive() {
		return isActive;
	}

	public Role getRole() { return role; }
	public void setRole(Role role) { this.role = role; }
	public String getK40UserId() { return k40UserId; }
	public void assignK40UserId(String k40UserId) {
		if (this.k40UserId != null && !this.k40UserId.equals(k40UserId)) {
			throw new IllegalStateException("El usuario ya tiene un ID asignado en la K40");
		}
		this.k40UserId = k40UserId;
	}

	public void setFirstName(String firstName) { this.firstName = firstName; }

	public void setLastName(String lastName) { this.lastName = lastName; }

	public void setEmail(String email) {
		if (email != null && !email.isBlank()) {
			this.email = email.trim().toLowerCase(java.util.Locale.ROOT);
		}
	}

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public void activate() {
		this.isActive = true;
	}

	public boolean isAdminDeactivated() {
		return isAdminDeactivated;
	}

	public void setAdminDeactivated(boolean deactivated) {
		this.isAdminDeactivated = deactivated;
	}

	public void updateUser(String firstName, String lastName){
		if (firstName!=null&&!firstName.isBlank()){
			this.firstName = firstName.trim();
		}
		if (lastName!=null&&!lastName.isBlank()){
			this.lastName = lastName.trim();
		}
	}
}
