package com.dayora.auth.web;

import com.dayora.auth.dto.AuthDtos.AdminUserDto;
import com.dayora.auth.dto.AuthDtos.ChangePasswordRequest;
import com.dayora.auth.dto.AuthDtos.OnboardingRequest;
import com.dayora.auth.dto.AuthDtos.UpdateProfileRequest;
import com.dayora.auth.dto.AuthDtos.UserDto;
import com.dayora.auth.service.ProfileService;
import com.dayora.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Current-user endpoints (E01-06, E01-07) and the admin-only user list (E01-08). */
@Tag(name = "Profile")
@RestController
public class MeController {

    private final ProfileService profiles;

    public MeController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/me")
    public UserDto me() {
        return profiles.me(CurrentUser.id());
    }

    @PutMapping("/api/me/onboarding")
    public UserDto onboarding(@Valid @RequestBody OnboardingRequest req) {
        return profiles.completeOnboarding(CurrentUser.id(), req);
    }

    @PutMapping("/api/me/profile")
    public UserDto update(@Valid @RequestBody UpdateProfileRequest req) {
        return profiles.update(CurrentUser.id(), req);
    }

    @PutMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        profiles.changePassword(CurrentUser.id(), req);
    }

    @GetMapping("/api/admin/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AdminUserDto> users() {
        return profiles.listUsers();
    }
}
