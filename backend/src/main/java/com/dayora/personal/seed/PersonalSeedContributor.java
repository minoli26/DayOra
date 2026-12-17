package com.dayora.personal.seed;

import com.dayora.demo.SeedContext;
import com.dayora.demo.SeedContributor;
import com.dayora.personal.domain.Habit;
import com.dayora.personal.domain.HabitCheckin;
import com.dayora.personal.domain.PersonalTask;
import com.dayora.personal.domain.PersonalTask.Category;
import com.dayora.personal.domain.Routine;
import com.dayora.personal.domain.RoutineInstance;
import com.dayora.personal.domain.RoutineStep;
import com.dayora.personal.domain.RoutineStepCheck;
import com.dayora.personal.domain.ShoppingItem;
import com.dayora.personal.repository.HabitCheckinRepository;
import com.dayora.personal.repository.HabitRepository;
import com.dayora.personal.repository.PersonalTaskRepository;
import com.dayora.personal.repository.RoutineInstanceRepository;
import com.dayora.personal.repository.RoutineRepository;
import com.dayora.personal.repository.RoutineStepCheckRepository;
import com.dayora.personal.repository.RoutineStepRepository;
import com.dayora.personal.repository.ShoppingItemRepository;
import com.dayora.personal.service.PersonalMath;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Demo to-dos, two routines with six weeks of history, three habits with streaks and a shopping list (E17). */
@Component
public class PersonalSeedContributor implements SeedContributor {

    private final PersonalTaskRepository tasks;
    private final RoutineRepository routines;
    private final RoutineStepRepository steps;
    private final RoutineInstanceRepository instances;
    private final RoutineStepCheckRepository checks;
    private final HabitRepository habits;
    private final HabitCheckinRepository checkins;
    private final ShoppingItemRepository shopping;

    public PersonalSeedContributor(PersonalTaskRepository tasks, RoutineRepository routines, RoutineStepRepository steps,
                                   RoutineInstanceRepository instances, RoutineStepCheckRepository checks,
                                   HabitRepository habits, HabitCheckinRepository checkins, ShoppingItemRepository shopping) {
        this.tasks = tasks;
        this.routines = routines;
        this.steps = steps;
        this.instances = instances;
        this.checks = checks;
        this.habits = habits;
        this.checkins = checkins;
        this.shopping = shopping;
    }

    @Override
    public int order() {
        return 60;
    }

    @Override
    public String name() {
        return "personal";
    }

    @Override
    public void seed(SeedContext ctx) {
        LocalDate today = ctx.today();
        // To-dos: some done over the last two weeks, some pending, one overdue.
        List<PersonalTask> ts = new ArrayList<>();
        ts.add(task(ctx, "Pay the water bill", Category.HOME, today, LocalTime.of(18, 0), 60, 15));
        ts.add(task(ctx, "Book dentist appointment", Category.HEALTH, today.minusDays(2), null, null, 10));
        ts.add(task(ctx, "Call grandma", Category.FAMILY, today.plusDays(1), LocalTime.of(19, 30), 30, 30));
        ts.add(task(ctx, "Renew library card", Category.ERRANDS, today.plusDays(4), null, 1440, 20));
        ts.add(task(ctx, "Plan Nimal's birthday treat", Category.SOCIAL, today.plusDays(9), null, null, 60));
        ts.add(task(ctx, "Sort out winter clothes", Category.HOME, null, null, null, null));
        String[] doneTitles = {"Laundry", "Top up phone", "Return borrowed notes", "Clean the room", "Post office errand",
            "Buy a birthday card", "Gym registration", "Repair bicycle tyre", "Pay internet bill"};
        for (int i = 0; i < doneTitles.length; i++) {
            PersonalTask t = task(ctx, doneTitles[i], i % 2 == 0 ? Category.HOME : Category.ERRANDS,
                    today.minusDays(Math.min(13, 1 + i * 3L / 2)), null, null, 20);
            t.setDone(true);
            t.setCompletedAt(t.getDueDate().atTime(17, 0).atZone(ctx.zone()).toInstant());
            ts.add(t);
        }
        tasks.saveAll(ts);

        Routine morning = routine(ctx, "Morning routine", Routine.TimeOfDay.MORNING, List.of(1, 2, 3, 4, 5, 6, 7), 25,
                List.of("Drink a glass of water", "Stretch for 10 minutes", "Check today's plan in DayOra"));
        Routine night = routine(ctx, "Wind-down", Routine.TimeOfDay.EVENING, List.of(1, 2, 3, 4, 5, 7), 20,
                List.of("Pack the bag for tomorrow", "Phone on charge outside the bed", "Read for 10 minutes"));
        history(ctx, morning, 0.85);
        history(ctx, night, 0.65);

        habit(ctx, "Drink 2 litres of water", "#0ea5e9", 7, 0.9, true);
        habit(ctx, "Read 20 pages", "#6366f1", 5, 0.7, false);
        habit(ctx, "30-minute walk", "#10b981", 4, 0.55, false);

        shopping.saveAll(List.of(
                item(ctx, "Rice 5 kg", "1", ShoppingItem.Kind.GROCERY, 1450),
                item(ctx, "Eggs", "10", ShoppingItem.Kind.GROCERY, 600),
                item(ctx, "Dhal 1 kg", "1", ShoppingItem.Kind.GROCERY, 380),
                item(ctx, "Toothpaste", "1", ShoppingItem.Kind.PERSONAL_CARE, 320),
                item(ctx, "A4 ruled book", "2", ShoppingItem.Kind.STATIONERY, 450),
                item(ctx, "Dish soap", "1", ShoppingItem.Kind.HOUSEHOLD, 290)));
    }

    private static PersonalTask task(SeedContext ctx, String title, Category category, LocalDate due, LocalTime time,
                                     Integer reminder, Integer estimate) {
        PersonalTask t = new PersonalTask();
        t.setUserId(ctx.userId());
        t.setTitle(title);
        t.setCategory(category);
        t.setDueDate(due);
        t.setDueTime(time);
        t.setReminderMinutes(reminder);
        t.setEstimateMinutes(estimate);
        if (reminder != null && due != null && due.isBefore(ctx.today())) {
            t.setRemindedAt(due.atStartOfDay(ctx.zone()).toInstant());
        }
        return t;
    }

    private Routine routine(SeedContext ctx, String name, Routine.TimeOfDay time, List<Integer> days, int minutes, List<String> titles) {
        Routine r = new Routine();
        r.setUserId(ctx.userId());
        r.setName(name);
        r.setTimeOfDay(time);
        r.setDaysMask(PersonalMath.mask(days));
        r.setDurationMinutes(minutes);
        routines.save(r);
        for (int i = 0; i < titles.size(); i++) {
            RoutineStep s = new RoutineStep();
            s.setUserId(ctx.userId());
            s.setRoutineId(r.getId());
            s.setTitle(titles.get(i));
            s.setSortOrder(i);
            steps.save(s);
        }
        return r;
    }

    /** Six weeks of days: fully done, partly done or skipped (no instance). */
    private void history(SeedContext ctx, Routine r, double doneChance) {
        List<RoutineStep> s = steps.findByRoutineIdOrderBySortOrderAsc(r.getId());
        for (LocalDate d = ctx.today().minusWeeks(6); d.isBefore(ctx.today()); d = d.plusDays(1)) {
            if (!PersonalMath.onDay(r.getDaysMask(), d)) {
                continue;
            }
            double roll = ctx.random().nextDouble();
            if (roll > doneChance + 0.1) {
                continue;
            }
            RoutineInstance i = new RoutineInstance();
            i.setUserId(ctx.userId());
            i.setRoutineId(r.getId());
            i.setDate(d);
            int checked = roll <= doneChance ? s.size() : 1;
            if (checked == s.size()) {
                i.setCompletedAt(d.atTime(r.getTimeOfDay() == Routine.TimeOfDay.MORNING ? 7 : 22, 15).atZone(ctx.zone()).toInstant());
            }
            instances.save(i);
            for (int k = 0; k < checked; k++) {
                RoutineStepCheck c = new RoutineStepCheck();
                c.setUserId(ctx.userId());
                c.setInstanceId(i.getId());
                c.setStepId(s.get(k).getId());
                checks.save(c);
            }
        }
    }

    private void habit(SeedContext ctx, String name, String color, int target, double chance, boolean today) {
        Habit h = new Habit();
        h.setUserId(ctx.userId());
        h.setName(name);
        h.setColor(color);
        h.setTargetPerWeek((short) target);
        habits.save(h);
        List<HabitCheckin> rows = new ArrayList<>();
        LocalDate start = ctx.today().minusWeeks(12);
        for (LocalDate d = start; d.isBefore(ctx.today()); d = d.plusDays(1)) {
            // The last six days are always done so the demo shows a live streak.
            boolean recent = !d.isBefore(ctx.today().minusDays(6));
            if ((recent && chance >= 0.7) || ctx.chance(ctx.isBusy(d) ? chance - 0.2 : chance)) {
                rows.add(checkin(ctx, h, d));
            }
        }
        if (today) {
            rows.add(checkin(ctx, h, ctx.today()));
        }
        checkins.saveAll(rows);
    }

    private static HabitCheckin checkin(SeedContext ctx, Habit h, LocalDate d) {
        HabitCheckin c = new HabitCheckin();
        c.setUserId(ctx.userId());
        c.setHabitId(h.getId());
        c.setDate(d);
        return c;
    }

    private static ShoppingItem item(SeedContext ctx, String name, String qty, ShoppingItem.Kind kind, int estimate) {
        ShoppingItem i = new ShoppingItem();
        i.setUserId(ctx.userId());
        i.setName(name);
        i.setQuantity(qty);
        i.setKind(kind);
        i.setEstimatedPrice(BigDecimal.valueOf(estimate));
        return i;
    }
}
