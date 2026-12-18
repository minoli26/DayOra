package com.dayora.auth.service;

import com.dayora.auth.domain.User;
import com.dayora.auth.domain.UserProfile;
import com.dayora.auth.dto.AuthDtos.AdminUserDto;
import com.dayora.auth.dto.AuthDtos.ChangePasswordRequest;
import com.dayora.auth.dto.AuthDtos.OnboardingRequest;
import com.dayora.auth.dto.AuthDtos.ProfileDto;
import com.dayora.auth.dto.AuthDtos.UpdateProfileRequest;
import com.dayora.auth.dto.AuthDtos.UserDto;
import com.dayora.auth.repository.RefreshTokenRepository;
import com.dayora.auth.repository.UserProfileRepository;
import com.dayora.auth.repository.UserRepository;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/** Current-user profile, onboarding and preferences (E01-06, E01-07). */
@Service
public class ProfileService {

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AppClock clock;

    public ProfileService(UserRepository users, UserProfileRepository profiles, RefreshTokenRepository refreshTokens,
                          PasswordEncoder passwordEncoder, AppClock clock) {
        this.users = users;
        this.profiles = profiles;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public UserDto me(UUID userId) {
        return toDto(user(userId));
    }

    @Transactional
    public UserDto completeOnboarding(UUID userId, OnboardingRequest req) {
        UserProfile p = profile(userId);
        p.setUserType(req.userType());
        p.setIncomeType(req.incomeType());
        p.setPaydayDay(req.paydayDay());
        p.setCurrency(req.currency() == null || req.currency().isBlank() ? "LKR" : req.currency().toUpperCase());
        p.setSleepStart(req.sleepStart());
        p.setSleepEnd(req.sleepEnd());
        p.setPreferredStudyTime(req.preferredStudyTime());
        p.setAreas(req.areas() == null || req.areas().isEmpty()
                ? UserProfile.Area.defaultsFor(req.userType())
                : EnumSet.copyOf(req.areas()));
        p.setOnboardingCompleted(true);
        return toDto(user(userId));
    }

    @Transactional
    public UserDto update(UUID userId, UpdateProfileRequest req) {
        User u = user(userId);
        UserProfile p = profile(userId);
        if (req.name() != null) u.setName(req.name().trim());
        if (req.userType() != null) p.setUserType(req.userType());
        if (req.incomeType() != null) p.setIncomeType(req.incomeType());
        if (req.paydayDay() != null) p.setPaydayDay(req.paydayDay());
        if (req.currency() != null) p.setCurrency(req.currency().toUpperCase());
        if (req.sleepStart() != null) p.setSleepStart(req.sleepStart());
        if (req.sleepEnd() != null) p.setSleepEnd(req.sleepEnd());
        if (req.preferredStudyTime() != null) p.setPreferredStudyTime(req.preferredStudyTime());
        if (req.theme() != null) p.setTheme(req.theme());
        if (req.notifyBudgetAlerts() != null) p.setNotifyBudgetAlerts(req.notifyBudgetAlerts());
        if (req.notifyBillReminders() != null) p.setNotifyBillReminders(req.notifyBillReminders());
        if (req.notifyEmail() != null) p.setNotifyEmail(req.notifyEmail());
        if (req.areas() != null && !req.areas().isEmpty()) p.setAreas(EnumSet.copyOf(req.areas()));
        return toDto(u);
    }

    /** Requires the current password; signs out every other session afterwards. */
    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest req) {
        User u = user(userId);
        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new BadRequestException("WRONG_PASSWORD", "Current password is incorrect");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        refreshTokens.revokeAllForUser(userId, clock.now());
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers() {
        return users.findAll().stream()
                .map(u -> new AdminUserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name(), u.isEnabled()))
                .toList();
    }

    UserDto toDto(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name(),
                ProfileDto.of(profile(u.getId())));
    }

    private User user(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("User"));
    }

    private UserProfile profile(UUID userId) {
        return profiles.findByUserId(userId).orElseThrow(() -> new NotFoundException("Profile"));
    }
}
