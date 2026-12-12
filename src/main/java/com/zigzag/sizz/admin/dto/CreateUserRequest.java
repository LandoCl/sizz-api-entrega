package com.zigzag.sizz.admin.dto;

import com.zigzag.sizz.user.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateUserRequest(
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotBlank @Email String email,
        @NotBlank String password,
        @NotNull Role role,
        Boolean sendVerificationEmail,
        Boolean isActiveImmediately
) {
    public CreateUserRequest(String firstName, String lastName, String email, String password, Role role) {
        this(firstName, lastName, email, password, role, null, null);
    }

    public boolean shouldSendEmail() {
        return sendVerificationEmail == null || sendVerificationEmail;
    }
    public boolean shouldBeActive() {
        return isActiveImmediately != null && isActiveImmediately;
    }
}
