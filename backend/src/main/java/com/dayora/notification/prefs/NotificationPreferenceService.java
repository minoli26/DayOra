package com.dayora.notification.prefs;

import com.dayora.auth.UserDirectory;
import com.dayora.auth.domain.UserProfile;
import com.dayora.common.exception.BadRequestException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Which notifications a user gets, on which channels and when to stay quiet (E19-04, E19-06). */
@Service
public class NotificationPreferenceService {

    private final NotificationPreferenceRepository preferences;
    private final NotificationTypeSettingRepository settings;
    private final UserDirectory users;

    public NotificationPreferenceService(NotificationPreferenceRepository preferences,
                                         NotificationTypeSettingRepository settings, UserDirectory users) {
        this.preferences = preferences;
        this.settings = settings;
        this.users = users;
    }

    public record Channels(boolean enabled, boolean push, boolean email) {
    }

    public record TypeDto(NotificationType type, String label, String description, boolean enabled, boolean push,
                          boolean email) {
    }

    /** {@code quietFollowsSleep}: the window comes from the sleep times in the profile. */
    public record PreferencesDto(boolean quietEnabled, boolean quietFollowsSleep, LocalTime quietStart,
                                 LocalTime quietEnd, boolean dailySummary, LocalTime summaryTime, List<TypeDto> types) {
    }

    public record TypeRequest(@NotNull NotificationType type, boolean enabled, boolean push, boolean email) {
    }

    public record PreferencesRequest(@NotNull Boolean quietEnabled, @NotNull Boolean quietFollowsSleep,
                                     LocalTime quietStart, LocalTime quietEnd, @NotNull Boolean dailySummary,
                                     LocalTime summaryTime, List<@Valid @NotNull TypeRequest> types) {
    }

    @Transactional(readOnly = true)
    public PreferencesDto get(UUID userId) {
        NotificationPreference p = preferences.findByUserId(userId).orElseGet(NotificationPreference::new);
        QuietHours quiet = quietHours(userId, p);
        Map<NotificationType, NotificationTypeSetting> saved = settings.findByUserId(userId).stream()
                .collect(Collectors.toMap(NotificationTypeSetting::getType, Function.identity()));
        boolean emailDefault = emailDefault(userId);
        List<TypeDto> types = Arrays.stream(NotificationType.values()).map(t -> {
            Channels c = channels(t, Optional.ofNullable(saved.get(t)), emailDefault);
            return new TypeDto(t, t.label(), t.description(), c.enabled(), c.push(), c.email());
        }).toList();
        return new PreferencesDto(p.isQuietEnabled(), p.getQuietStart() == null, quiet.start(), quiet.end(),
                p.isDailySummary(), p.getSummaryTime(), types);
    }

    @Transactional
    public PreferencesDto save(UUID userId, PreferencesRequest req) {
        NotificationPreference p = preferences.findByUserId(userId).orElseGet(() -> {
            NotificationPreference n = new NotificationPreference();
            n.setUserId(userId);
            return n;
        });
        if (!req.quietFollowsSleep() && (req.quietStart() == null || req.quietEnd() == null)) {
            throw new BadRequestException("QUIET_HOURS_REQUIRED", "Set when quiet hours start and end.");
        }
        p.setQuietEnabled(req.quietEnabled());
        p.setQuietStart(req.quietFollowsSleep() ? null : req.quietStart());
        p.setQuietEnd(req.quietFollowsSleep() ? null : req.quietEnd());
        p.setDailySummary(req.dailySummary());
        if (req.summaryTime() != null) {
            p.setSummaryTime(req.summaryTime());
        }
        preferences.save(p);
        for (TypeRequest t : req.types() == null ? List.<TypeRequest>of() : req.types()) {
            NotificationTypeSetting s = settings.findByUserIdAndType(userId, t.type()).orElseGet(() -> {
                NotificationTypeSetting n = new NotificationTypeSetting();
                n.setUserId(userId);
                n.setType(t.type());
                return n;
            });
            s.setEnabled(t.enabled());
            s.setPush(t.push());
            s.setEmail(t.email());
            settings.save(s);
        }
        return get(userId);
    }

    @Transactional(readOnly = true)
    public Channels setting(UUID userId, String type) {
        NotificationType known;
        try {
            known = NotificationType.valueOf(type);
        } catch (IllegalArgumentException e) {
            return new Channels(true, true, false);
        }
        return channels(known, settings.findByUserIdAndType(userId, known), emailDefault(userId));
    }

    @Transactional(readOnly = true)
    public QuietHours quietHours(UUID userId) {
        return quietHours(userId, preferences.findByUserId(userId).orElseGet(NotificationPreference::new));
    }

    private QuietHours quietHours(UUID userId, NotificationPreference p) {
        if (p.getQuietStart() != null && p.getQuietEnd() != null) {
            return new QuietHours(p.isQuietEnabled(), p.getQuietStart(), p.getQuietEnd());
        }
        Optional<UserProfile> profile = users.profile(userId);
        LocalTime start = profile.map(UserProfile::getSleepStart).orElse(QuietHours.DEFAULT_START);
        LocalTime end = profile.map(UserProfile::getSleepEnd).orElse(QuietHours.DEFAULT_END);
        return new QuietHours(p.isQuietEnabled(), start, end);
    }

    /** "Email notifications" in the profile is the default for types without their own choice. */
    private boolean emailDefault(UUID userId) {
        return users.profile(userId).map(UserProfile::isNotifyEmail).orElse(false);
    }

    private static Channels channels(NotificationType type, Optional<NotificationTypeSetting> s, boolean emailDefault) {
        return s.map(x -> new Channels(x.isEnabled(), x.isPush(), x.isEmail()))
                .orElse(new Channels(true, true, emailDefault && type != NotificationType.ALARM));
    }
}
