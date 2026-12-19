package com.dayora.notification.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.notification.alarm.Alarm;
import com.dayora.notification.alarm.AlarmService;
import com.dayora.notification.alarm.AlarmService.AlarmRequest;
import org.springframework.stereotype.Component;

import java.time.LocalTime;
import java.util.Set;

/** Demo alarms (E19): a weekday wake-up alarm and a switched-off weekend one. */
@Component
public class NotificationSeedContributor implements SeedContributor {

    private final AlarmService alarms;

    public NotificationSeedContributor(AlarmService alarms) {
        this.alarms = alarms;
    }

    @Override
    public int order() {
        return 75;
    }

    @Override
    public String name() {
        return "alarms";
    }

    @Override
    public void seed(SeedContext ctx) {
        alarms.create(ctx.userId(), new AlarmRequest("Wake up for lectures", LocalTime.of(6, 15),
                Set.of(1, 2, 3, 4, 5), Alarm.Sound.GENTLE, true, true));
        alarms.create(ctx.userId(), new AlarmRequest("Weekend shift", LocalTime.of(8, 0), Set.of(6),
                Alarm.Sound.CHIME, false, false));
    }
}
