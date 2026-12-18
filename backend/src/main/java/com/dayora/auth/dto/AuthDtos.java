package com.dayora.auth.dto;

import com.dayora.auth.domain.UserProfile;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

/** Request / response bodies of the auth and profile APIs. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 100, message = "must be at least 8 characters") String password) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 100, message = "must be at least 8 characters") String newPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100, message = "must be at least 8 characters") String newPassword) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresIn, UserDto user) {
    }

    public record UserDto(UUID id, String name, String email, String role, ProfileDto profile) {
    }

    public record ProfileDto(
            UserProfile.UserType userType,
            UserProfile.IncomeType incomeType,
            Integer paydayDay,
            String currency,
            LocalTime sleepStart,
            LocalTime sleepEnd,
            UserProfile.StudyTime preferredStudyTime,
            UserProfile.Theme theme,
            boolean notifyBudgetAlerts,
            boolean notifyBillReminders,
            boolean notifyEmail,
            Set<UserProfile.Area> areas,
            boolean onboardingCompleted) {

        public static ProfileDto of(UserProfile p) {
            return new ProfileDto(p.getUserType(), p.getIncomeType(), p.getPaydayDay(), p.getCurrency(),
                    p.getSleepStart(), p.getSleepEnd(), p.getPreferredStudyTime(), p.getTheme(),
                    p.isNotifyBudgetAlerts(), p.isNotifyBillReminders(), p.isNotifyEmail(),
                    p.getAreas(), p.isOnboardingCompleted());
        }
    }

    /** Onboarding wizard (E01-06). */
    public record OnboardingRequest(
            @NotNull UserProfile.UserType userType,
            @NotNull UserProfile.IncomeType incomeType,
            @Min(1) @Max(31) Integer paydayDay,
            @Size(min = 3, max = 3) String currency,
            LocalTime sleepStart,
            LocalTime sleepEnd,
            UserProfile.StudyTime preferredStudyTime,
            /* optional: defaults from userType when left out */
            @Size(min = 1) Set<UserProfile.Area> areas) {
    }

    /** Edit profile and preferences (E01-07). Null fields are left unchanged. */
    public record UpdateProfileRequest(
            @Size(min = 1, max = 100) String name,
            UserProfile.UserType userType,
            UserProfile.IncomeType incomeType,
            @Min(1) @Max(31) Integer paydayDay,
            @Size(min = 3, max = 3) String currency,
            LocalTime sleepStart,
            LocalTime sleepEnd,
            UserProfile.StudyTime preferredStudyTime,
            UserProfile.Theme theme,
            Boolean notifyBudgetAlerts,
            Boolean notifyBillReminders,
            Boolean notifyEmail,
            @Size(min = 1, message = "Pick at least one area") Set<UserProfile.Area> areas) {
    }

    public record AdminUserDto(UUID id, String name, String email, String role, boolean enabled) {
    }
}
