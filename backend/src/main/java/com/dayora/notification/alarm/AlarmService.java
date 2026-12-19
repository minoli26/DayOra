package com.dayora.notification.alarm;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.notification.Notification;
import com.dayora.notification.NotificationService;
import com.dayora.notification.alarm.Alarm.Sound;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Alarms (E19-03). An open DayOra tab rings by itself at {@code nextAt}; this service sends the notification, which
 * reaches closed browsers and phones through Web Push.
 */
@Service
public class AlarmService {

    private static final Logger log = LoggerFactory.getLogger(AlarmService.class);
    static final int MAX_ALARMS = 50;
    /** After downtime an alarm that should have rung longer ago than this is skipped instead of ringing late. */
    static final Duration STALE = Duration.ofMinutes(10);

    private final AlarmRepository alarms;
    private final NotificationService notifications;
    private final AppClock clock;
    private final TransactionTemplate tx;

    public AlarmService(AlarmRepository alarms, NotificationService notifications, AppClock clock,
                        PlatformTransactionManager txManager) {
        this.alarms = alarms;
        this.notifications = notifications;
        this.clock = clock;
        this.tx = new TransactionTemplate(txManager);
    }

    public record AlarmRequest(@NotBlank @Size(max = 80) String label, @NotNull LocalTime time,
                               Set<@NotNull @Min(1) @Max(7) Integer> days, Sound sound, Boolean urgent,
                               Boolean enabled) {
    }

    public record AlarmDto(UUID id, String label, LocalTime time, List<Integer> days, Sound sound, boolean urgent,
                           boolean enabled, Instant nextAt, Instant snoozedUntil) {
    }

    @Transactional(readOnly = true)
    public List<AlarmDto> list(UUID userId) {
        return alarms.findByUserIdOrderByTimeAsc(userId).stream().map(AlarmService::dto).toList();
    }

    @Transactional
    public AlarmDto create(UUID userId, AlarmRequest req) {
        if (alarms.countByUserId(userId) >= MAX_ALARMS) {
            throw new BadRequestException("TOO_MANY_ALARMS", "You can have at most " + MAX_ALARMS + " alarms.");
        }
        Alarm a = new Alarm();
        a.setUserId(userId);
        apply(a, req);
        return dto(alarms.save(a));
    }

    @Transactional
    public AlarmDto update(UUID userId, UUID id, AlarmRequest req) {
        Alarm a = require(userId, id);
        apply(a, req);
        return dto(a);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        alarms.delete(require(userId, id));
    }

    @Transactional
    public AlarmDto snooze(UUID userId, UUID id, int minutes) {
        Alarm a = require(userId, id);
        a.setSnoozedUntil(clock.now().plus(Duration.ofMinutes(minutes)));
        return dto(a);
    }

    /** Every few seconds: ring what is due and move repeating alarms to their next day. */
    public int ringDue() {
        int rung = 0;
        for (UUID id : alarms.dueIds(clock.now())) {
            try {
                if (Boolean.TRUE.equals(tx.execute(t -> alarms.findById(id).map(this::ring).orElse(false)))) {
                    rung++;
                }
            } catch (RuntimeException e) {
                log.warn("Alarm {} failed: {}", id, e.toString());
            }
        }
        return rung;
    }

    private boolean ring(Alarm a) {
        Instant now = clock.now();
        boolean ring = false;
        if (reached(a.getSnoozedUntil(), now)) {
            ring = fresh(a.getSnoozedUntil(), now);
            a.setSnoozedUntil(null);
        }
        if (reached(a.getNextAt(), now)) {
            ring |= fresh(a.getNextAt(), now);
            boolean once = a.getDaysMask() == 0;
            a.setEnabled(!once);
            a.setNextAt(once ? null : AlarmMath.next(a.getTime(), a.getDaysMask(), now, clock.zone()));
        }
        if (ring) {
            notifications.notify(a.getUserId(), "ALARM",
                    a.isUrgent() ? Notification.Severity.CRITICAL : Notification.Severity.INFO,
                    "Alarm: " + a.getLabel(),
                    "It is " + DateTimeFormatter.ofPattern("HH:mm").format(clock.zonedNow()) + ".", "/clock",
                    "ALARM", a.getId());
        }
        return ring;
    }

    private static boolean reached(Instant at, Instant now) {
        return at != null && !at.isAfter(now);
    }

    private static boolean fresh(Instant at, Instant now) {
        return !at.isBefore(now.minus(STALE));
    }

    private void apply(Alarm a, AlarmRequest req) {
        a.setLabel(req.label().trim());
        a.setTime(req.time().truncatedTo(ChronoUnit.MINUTES));
        a.setDaysMask(AlarmMath.mask(req.days() == null ? Set.of() : req.days()));
        a.setSound(req.sound() == null ? Sound.CLASSIC : req.sound());
        a.setUrgent(!Boolean.FALSE.equals(req.urgent()));
        a.setEnabled(!Boolean.FALSE.equals(req.enabled()));
        a.setSnoozedUntil(null);
        a.setNextAt(a.isEnabled() ? AlarmMath.next(a.getTime(), a.getDaysMask(), clock.now(), clock.zone()) : null);
    }

    private Alarm require(UUID userId, UUID id) {
        return alarms.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Alarm"));
    }

    private static AlarmDto dto(Alarm a) {
        return new AlarmDto(a.getId(), a.getLabel(), a.getTime(), AlarmMath.days(a.getDaysMask()), a.getSound(),
                a.isUrgent(), a.isEnabled(), a.getNextAt(), a.getSnoozedUntil());
    }
}
