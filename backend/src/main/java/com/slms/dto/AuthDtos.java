package com.slms.dto;

import com.slms.domain.enums.MembershipTier;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank(message = "Full name is required") @Size(max = 120) String name,
            @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address") String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be at least 8 characters") String password,
            @NotBlank(message = "Roll number is required") @Size(max = 40) String rollNumber,
            @NotBlank(message = "Department is required") @Size(max = 80) String department,
            @Min(1) @Max(8) Integer studyYear,
            @NotNull(message = "Choose UG, PG or FACULTY") MembershipTier tier
    ) {
    }

    public record LoginRequest(
            @NotBlank(message = "Email is required") @Email String email,
            @NotBlank(message = "Password is required") String password
    ) {
    }

    public record RefreshRequest(@NotBlank(message = "Refresh token is required") String refreshToken) {
    }

    public record MemberSummary(Long id, String rollNumber, String department, Integer studyYear,
                                MembershipTier tier, LocalDate membershipExpiry, boolean blocked, int lateReturns) {
    }

    public record UserSummary(Long id, String name, String email, String role, String status,
                              LocalDate createdAt, MemberSummary member) {
    }

    public record AuthResponse(String accessToken, String refreshToken, long expiresInSeconds, UserSummary user) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72) @Pattern(regexp = ".*[A-Za-z].*", message = "Use at least one letter") String newPassword
    ) {
    }
}
