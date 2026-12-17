package com.dayora.study.session.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleDto;
import com.dayora.study.session.domain.StudyLog;
import com.dayora.study.session.domain.StudySession;
import com.dayora.study.session.repository.StudyLogRepository;
import com.dayora.study.session.repository.StudySessionRepository;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Six weeks of study logs (more in exam weeks) and planned evening sessions for next week (E00-11 + E11). */
@Component
public class StudySeedContributor implements SeedContributor {

    private final AcademicService academic;
    private final StudyLogRepository logs;
    private final StudySessionRepository sessions;

    public StudySeedContributor(AcademicService academic, StudyLogRepository logs, StudySessionRepository sessions) {
        this.academic = academic;
        this.logs = logs;
        this.sessions = sessions;
    }

    @Override
    public int order() {
        return 40;
    }

    @Override
    public String name() {
        return "study logs";
    }

    @Override
    public void seed(SeedContext ctx) {
        List<ModuleDto> modules = academic.listModules(ctx.userId(), null);
        if (modules.isEmpty()) {
            return;
        }
        List<StudyLog> rows = new ArrayList<>();
        List<StudySession> planned = new ArrayList<>();
        for (LocalDate day = ctx.today().minusWeeks(6); day.isBefore(ctx.today()); day = day.plusDays(1)) {
            boolean busy = ctx.isBusy(day) || ctx.isBusy(day.plusWeeks(1));
            boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
            int count = busy ? 2 : (ctx.chance(weekend ? 0.4 : 0.7) ? 1 : 0);
            for (int i = 0; i < count; i++) {
                ModuleDto m = modules.get(ctx.random().nextInt(modules.size()));
                int minutes = ctx.between(busy ? 50 : 25, busy ? 150 : 90, 25);
                StudyLog l = new StudyLog();
                l.setUserId(ctx.userId());
                l.setModuleId(m.id());
                l.setStartedAt(day.atTime(i == 0 ? 19 : 15, 0).atZone(ctx.zone()).toInstant());
                l.setDurationMinutes(minutes);
                boolean timer = ctx.chance(0.6);
                l.setSource(timer ? StudyLog.Source.TIMER : StudyLog.Source.MANUAL);
                l.setPomodoros(timer ? Math.max(1, minutes / 25) : 0);
                l.setFocusRating((short) ctx.between(busy ? 2 : 3, 5, 1));
                rows.add(l);
                if (ctx.chance(0.8)) {
                    planned.add(session(ctx, m, day, Math.max(30, minutes - ctx.between(-30, 45, 15)),
                            StudySession.Status.DONE));
                }
            }
        }
        for (int d = 1; d <= 7; d++) {
            LocalDate day = ctx.today().plusDays(d);
            ModuleDto m = modules.get(d % modules.size());
            planned.add(session(ctx, m, day, 90, StudySession.Status.PLANNED));
        }
        logs.saveAll(rows);
        sessions.saveAll(planned);
    }

    private static StudySession session(SeedContext ctx, ModuleDto m, LocalDate day, int minutes,
                                        StudySession.Status status) {
        StudySession s = new StudySession();
        s.setUserId(ctx.userId());
        s.setModuleId(m.id());
        s.setTitle("Revise " + m.code());
        s.setPlannedStart(day.atTime(19, 0).atZone(ctx.zone()).toInstant());
        s.setPlannedMinutes(minutes);
        s.setStatus(status);
        return s;
    }
}
