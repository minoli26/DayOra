package com.dayora.auth.service;

import com.dayora.auth.domain.PasswordResetToken;
import com.dayora.auth.domain.RefreshToken;
import com.dayora.auth.domain.User;
import com.dayora.auth.domain.UserProfile;
import com.dayora.auth.dto.AuthDtos.ForgotPasswordRequest;
import com.dayora.auth.dto.AuthDtos.LoginRequest;
import com.dayora.auth.dto.AuthDtos.RegisterRequest;
import com.dayora.auth.dto.AuthDtos.ResetPasswordRequest;
import com.dayora.auth.dto.AuthDtos.TokenResponse;
import com.dayora.auth.event.UserRegisteredEvent;
import com.dayora.auth.repository.PasswordResetTokenRepository;
import com.dayora.auth.repository.RefreshTokenRepository;
import com.dayora.auth.repository.UserProfileRepository;
import com.dayora.auth.repository.UserRepository;
import com.dayora.common.config.DayoraProperties;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.UnauthorizedException;
import com.dayora.common.time.AppClock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

/** Register, login, refresh, logout and password reset (E01-01 .. E01-04). */
@Service
public class AuthService {

    static final Duration RESET_TTL = Duration.ofMinutes(30);
    private static final String INVALID_LOGIN = "Invalid email or password";

    private final UserRepository users;
    private final UserProfileRepository profiles;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final AuthMailer mailer;
    private final ApplicationEventPublisher events;
    private final ProfileService profileService;
    private final AppClock clock;
    private final Duration refreshTtl;

    public AuthService(UserRepository users, UserProfileRepository profiles, RefreshTokenRepository refreshTokens,
                       PasswordResetTokenRepository resetTokens, PasswordEncoder passwordEncoder, JwtService jwt,
                       AuthMailer mailer, ApplicationEventPublisher events, ProfileService profileService,
                       AppClock clock, DayoraProperties props) {
        this.users = users;
        this.profiles = profiles;
        this.refreshTokens = refreshTokens;
        this.resetTokens = resetTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwt = jwt;
        this.mailer = mailer;
        this.events = events;
        this.profileService = profileService;
        this.clock = clock;
        this.refreshTtl = Duration.ofDays(props.jwt().refreshTokenDays());
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = normalise(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("EMAIL_TAKEN", "An account with this email already exists");
        }
        User user = new User();
        user.setEmail(email);
        user.setName(req.name().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        users.save(user);

        UserProfile profile = new UserProfile();
        profile.setUserId(user.getId());
        profiles.save(profile);

        events.publishEvent(new UserRegisteredEvent(user.getId(), user.getEmail(), user.getName()));
        return issueTokens(user);
    }

    @Transactional
    public TokenResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(normalise(req.email()))
                .filter(User::isEnabled)
                .filter(u -> passwordEncoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", INVALID_LOGIN));
        return issueTokens(user);
    }

    /** Rotates the refresh token. Re-using a revoked token revokes every session of that user. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public TokenResponse refresh(String rawRefreshToken) {
        Instant now = clock.now();
        RefreshToken token = refreshTokens.findByTokenHash(Tokens.sha256(rawRefreshToken))
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Session expired"));
        if (token.getRevokedAt() != null) {
            refreshTokens.revokeAllForUser(token.getUserId(), now);
            throw new UnauthorizedException("INVALID_REFRESH_TOKEN", "Session expired");
        }
        if (!token.isActive(now)) {
            throw new UnauthorizedException("INVALID_REFRESH_TOKEN", "Session expired");
        }
        token.setRevokedAt(now);
        User user = users.findById(token.getUserId()).filter(User::isEnabled)
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Session expired"));
        return issueTokens(user);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokens.findByTokenHash(Tokens.sha256(rawRefreshToken))
                .filter(t -> t.getRevokedAt() == null)
                .ifPresent(t -> t.setRevokedAt(clock.now()));
    }

    /** Always succeeds so the endpoint cannot be used to discover which emails have accounts. */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest req) {
        users.findByEmailIgnoreCase(normalise(req.email())).filter(User::isEnabled).ifPresent(user -> {
            String raw = Tokens.random();
            PasswordResetToken token = new PasswordResetToken();
            token.setUserId(user.getId());
            token.setTokenHash(Tokens.sha256(raw));
            token.setExpiresAt(clock.now().plus(RESET_TTL));
            resetTokens.save(token);
            mailer.sendPasswordReset(user.getEmail(), user.getName(), raw);
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        Instant now = clock.now();
        PasswordResetToken token = resetTokens.findByTokenHash(Tokens.sha256(req.token()))
                .filter(t -> t.isUsable(now))
                .orElseThrow(() -> new BadRequestException("INVALID_RESET_TOKEN",
                        "This reset link is invalid or has expired"));
        token.setUsedAt(now);
        User user = users.findById(token.getUserId()).orElseThrow();
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        refreshTokens.revokeAllForUser(user.getId(), now);
    }

    private TokenResponse issueTokens(User user) {
        String raw = Tokens.random();
        RefreshToken refresh = new RefreshToken();
        refresh.setUserId(user.getId());
        refresh.setTokenHash(Tokens.sha256(raw));
        refresh.setExpiresAt(clock.now().plus(refreshTtl));
        refreshTokens.save(refresh);
        return new TokenResponse(jwt.issueAccessToken(user), raw, jwt.accessTokenSeconds(),
                profileService.toDto(user));
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
