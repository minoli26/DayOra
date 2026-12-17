package com.dayora.study.academic.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.study.academic.domain.LectureSlot;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleRequest;
import com.dayora.study.academic.service.AcademicService.SemesterRequest;
import com.dayora.study.academic.service.AcademicService.SlotRequest;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.UUID;

/** Demo semester with five modules and a weekly lecture timetable (E00-11 + E09). */
@Component
public class AcademicSeedContributor implements SeedContributor {

    private final AcademicService academic;

    public AcademicSeedContributor(AcademicService academic) {
        this.academic = academic;
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public String name() {
        return "lectures";
    }

    @Override
    public void seed(SeedContext ctx) {
        UUID user = ctx.userId();
        UUID past = academic.createSemester(user, new SemesterRequest("Year 1 Semester 2",
                ctx.today().minusWeeks(40), ctx.today().minusWeeks(22), false)).id();
        academic.archive(user, past);
        academic.createModule(user, new ModuleRequest(past, "SE1020", "Object Oriented Programming",
                new BigDecimal("4"), "Dr. Perera", "#0ea5e9"));
        academic.createModule(user, new ModuleRequest(past, "IT1040", "Database Systems",
                new BigDecimal("3"), "Ms. Silva", "#f97316"));

        UUID sem = academic.createSemester(user, new SemesterRequest("Year 2 Semester 1",
                SeedContext.monday(ctx.today()).minusWeeks(10), SeedContext.monday(ctx.today()).plusWeeks(8).minusDays(1),
                true)).id();
        UUID se = module(user, sem, "SE2020", "Software Architecture", "3", "Dr. Fernando", "#6366f1");
        UUID ds = module(user, sem, "IT2030", "Data Structures & Algorithms", "4", "Prof. Wickramasinghe", "#0ea5e9");
        UUID ml = module(user, sem, "IT2050", "Machine Learning Basics", "3", "Dr. Jayasuriya", "#a855f7");
        UUID web = module(user, sem, "SE2040", "Web Application Development", "3", "Mr. Bandara", "#14b8a6");
        UUID st = module(user, sem, "MA2010", "Probability & Statistics", "2", "Ms. Gunawardena", "#f59e0b");

        slot(user, se, 1, "08:30", "10:30", LectureSlot.Type.LECTURE, "Main Hall A", null);
        slot(user, ds, 1, "13:00", "15:00", LectureSlot.Type.LECTURE, "Lab Building 3", null);
        slot(user, ds, 3, "10:30", "12:30", LectureSlot.Type.LAB, "Computer Lab 2", null);
        slot(user, ml, 2, "09:00", "11:00", LectureSlot.Type.LECTURE, null, "https://meet.example.com/ml");
        slot(user, ml, 4, "14:00", "16:00", LectureSlot.Type.LAB, "AI Lab", null);
        slot(user, web, 3, "08:30", "10:30", LectureSlot.Type.LECTURE, "Main Hall B", null);
        slot(user, web, 5, "10:00", "12:00", LectureSlot.Type.LAB, "Computer Lab 1", null);
        slot(user, st, 2, "13:30", "15:00", LectureSlot.Type.LECTURE, "Room 204", null);
        slot(user, st, 4, "10:00", "11:00", LectureSlot.Type.TUTORIAL, "Room 105", null);
    }

    private UUID module(UUID user, UUID sem, String code, String name, String credits, String lecturer, String color) {
        return academic.createModule(user, new ModuleRequest(sem, code, name, new BigDecimal(credits), lecturer, color))
                .id();
    }

    private void slot(UUID user, UUID module, int day, String start, String end, LectureSlot.Type type, String venue,
                      String link) {
        academic.addSlot(user, module, new SlotRequest(day, LocalTime.parse(start), LocalTime.parse(end), type, venue,
                link, true));
    }
}
