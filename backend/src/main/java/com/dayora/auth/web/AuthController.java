package com.dayora.auth.web;

import com.dayora.auth.dto.AuthDtos.ForgotPasswordRequest;
import com.dayora.auth.dto.AuthDtos.LoginRequest;
import com.dayora.auth.dto.AuthDtos.RefreshRequest;
import com.dayora.auth.dto.AuthDtos.RegisterRequest;
import com.dayora.auth.dto.AuthDtos.ResetPasswordRequest;
import com.dayora.auth.dto.AuthDtos.TokenResponse;
import com.dayora.auth.service.AuthService;
import com.dayora.common.security.limit.LoginGuard;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public authentication endpoints (E01-01 .. E01-04). */
@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final LoginGuard guard;

    public AuthController(AuthService auth, LoginGuard guard) {
        this.auth = auth;
        this.guard = guard;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        guard.attempt(req.email(), http.getRemoteAddr());
        TokenResponse res = auth.login(req);
        guard.succeeded(req.email(), http.getRemoteAddr());
        return res;
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return auth.refresh(req.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest req) {
        auth.logout(req.refreshToken());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        auth.forgotPassword(req);
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        auth.resetPassword(req);
    }
}
