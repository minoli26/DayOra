package com.dayora.study.academic.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.ConflictException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import com.dayora.study.academic.domain.LectureSlot;
import com.dayora.study.academic.domain.Semester;
import com.dayora.study.academic.domain.StudyModule;
import com.dayora.study.academic.repository.LectureSlotRepository;
import com.dayora.study.academic.repository.SemesterRepository;
import com.dayora.study.academic.repository.StudyModuleRepository;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Semesters (E09-01), modules (E09-02), weekly timetable (E09-03) and the module detail view (E09-04). */
@Service
public class AcademicService {

    private final SemesterRepository semesters;
    private final StudyModuleRepository modules;
    private final LectureSlotRepository slots;
    /** Looked up lazily: contributors depend on this service, so they cannot be constructor-injected. */
    private final ObjectProvider<ModuleSummaryContributor> summaries;
    private final AppClock clock;

    public AcademicService(SemesterRepository semesters, StudyModuleRepository modules, LectureSlotRepository slots,
                           ObjectProvider<ModuleSummaryContributor> summaries, AppClock clock) {
        this.semesters = semesters;
        this.modules = modules;
        this.slots = slots;
        this.summaries = summaries;
        this.clock = clock;
    }

    // ---------- DTOs ----------

    public record SemesterRequest(@NotBlank @Size(max = 80) String name, @NotNull LocalDate startDate,
                                  @NotNull LocalDate endDate, Boolean active) {
    }

    public record SemesterDto(UUID id, String name, LocalDate startDate, LocalDate endDate, boolean active,
                              boolean archived, int moduleCount, BigDecimal totalCredits, int weekNumber,
                              int totalWeeks) {
    }

    public record ModuleRequest(@NotNull UUID semesterId, @NotBlank @Size(max = 20) String code,
                                @NotBlank @Size(max = 120) String name,
                                @NotNull @DecimalMin("0") @DecimalMax("60") BigDecimal credits,
                                @Size(max = 120) String lecturer,
                                @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "use a colour like #6366f1") String color) {
    }

    public record SlotRequest(@NotNull @Min(1) @Max(7) Integer dayOfWeek, @NotNull LocalTime startTime,
                              @NotNull LocalTime endTime, LectureSlot.Type type, @Size(max = 120) String venue,
                              @Size(max = 500) String link, Boolean fixed) {
    }

    public record SlotDto(UUID id, UUID moduleId, int dayOfWeek, LocalTime startTime, LocalTime endTime,
                          LectureSlot.Type type, String venue, String link, boolean fixed) {
    }

    public record ModuleDto(UUID id, UUID semesterId, String code, String name, BigDecimal credits, String lecturer,
                            String color, int weeklySlots, double weeklyHours) {
    }

    public record ModuleDetailDto(ModuleDto module, SemesterDto semester, List<SlotDto> slots,
                                  List<ModuleSummaryContributor.Item> summary) {
    }

    /** Small reference other epics use to label rows with the module. */
    public record ModuleRef(UUID id, String code, String name, String color, BigDecimal credits, UUID semesterId) {
    }

    public record ClassDto(UUID slotId, UUID moduleId, String moduleCode, String moduleName, String color,
                           LocalDate date, LocalTime startTime, LocalTime endTime, LectureSlot.Type type,
                           String venue, String link, boolean fixed) {
    }

    // ---------- semesters ----------

    @Transactional(readOnly = true)
    public List<SemesterDto> listSemesters(UUID userId) {
        return semesters.findByUserIdOrderByStartDateDesc(userId).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public Optional<SemesterDto> activeSemester(UUID userId) {
        return semesters.findByUserIdAndActiveTrue(userId).map(this::toDto);
    }

    @Transactional
    public SemesterDto createSemester(UUID userId, SemesterRequest req) {
        requireDates(req.startDate(), req.endDate());
        Semester s = new Semester();
        s.setUserId(userId);
        apply(s, req);
        boolean makeActive = Boolean.TRUE.equals(req.active()) || semesters.findByUserIdAndActiveTrue(userId).isEmpty();
        semesters.saveAndFlush(s);
        if (makeActive) {
            activate(userId, s.getId());
        }
        return toDto(s);
    }

    @Transactional
    public SemesterDto updateSemester(UUID userId, UUID id, SemesterRequest req) {
        requireDates(req.startDate(), req.endDate());
        Semester s = semester(userId, id);
        apply(s, req);
        if (Boolean.TRUE.equals(req.active()) && !s.isActive()) {
            return activate(userId, id);
        }
        return toDto(s);
    }

    /** Makes this the one active semester; the previous active one is deactivated (not archived). */
    @Transactional
    public SemesterDto activate(UUID userId, UUID id) {
        Semester target = semester(userId, id);
        semesters.findByUserIdAndActiveTrue(userId).filter(s -> !s.getId().equals(id)).ifPresent(s -> {
            s.setActive(false);
            semesters.saveAndFlush(s);
        });
        target.setActive(true);
        target.setArchived(false);
        semesters.saveAndFlush(target);
        return toDto(target);
    }

    /** Archived semesters stay for history and GPA but are hidden from day-to-day lists. */
    @Transactional
    public SemesterDto archive(UUID userId, UUID id) {
        Semester s = semester(userId, id);
        s.setActive(false);
        s.setArchived(true);
        return toDto(s);
    }

    @Transactional
    public void deleteSemester(UUID userId, UUID id) {
        semesters.delete(semester(userId, id));
    }

    // ---------- modules ----------

    @Transactional(readOnly = true)
    public List<ModuleDto> listModules(UUID userId, UUID semesterId) {
        UUID sid = semesterId;
        if (sid == null) {
            Optional<Semester> active = semesters.findByUserIdAndActiveTrue(userId);
            if (active.isEmpty()) {
                return List.of();
            }
            sid = active.get().getId();
        } else {
            semester(userId, sid);
        }
        List<StudyModule> list = modules.findByUserIdAndSemesterIdOrderByCodeAsc(userId, sid);
        Map<UUID, List<LectureSlot>> bySlot = slots.findByModuleIdIn(list.stream().map(StudyModule::getId).toList())
                .stream().collect(Collectors.groupingBy(LectureSlot::getModuleId));
        return list.stream().map(m -> toDto(m, bySlot.getOrDefault(m.getId(), List.of()))).toList();
    }

    @Transactional
    public ModuleDto createModule(UUID userId, ModuleRequest req) {
        semester(userId, req.semesterId());
        if (modules.existsBySemesterIdAndCodeIgnoreCase(req.semesterId(), req.code().trim())) {
            throw new ConflictException("MODULE_CODE_TAKEN", "A module with this code already exists in the semester");
        }
        StudyModule m = new StudyModule();
        m.setUserId(userId);
        apply(m, req);
        modules.save(m);
        return toDto(m, List.of());
    }

    @Transactional
    public ModuleDto updateModule(UUID userId, UUID id, ModuleRequest req) {
        StudyModule m = module(userId, id);
        semester(userId, req.semesterId());
        if (!m.getCode().equalsIgnoreCase(req.code().trim())
                && modules.existsBySemesterIdAndCodeIgnoreCase(req.semesterId(), req.code().trim())) {
            throw new ConflictException("MODULE_CODE_TAKEN", "A module with this code already exists in the semester");
        }
        apply(m, req);
        return toDto(m, slots.findByModuleIdOrderByDayOfWeekAscStartTimeAsc(id));
    }

    @Transactional
    public void deleteModule(UUID userId, UUID id) {
        modules.delete(module(userId, id));
    }

    @Transactional(readOnly = true)
    public ModuleDetailDto detail(UUID userId, UUID id) {
        StudyModule m = module(userId, id);
        List<LectureSlot> list = slots.findByModuleIdOrderByDayOfWeekAscStartTimeAsc(id);
        List<ModuleSummaryContributor.Item> facts = new ArrayList<>();
        summaries.orderedStream().forEach(c -> facts.addAll(c.summarize(userId, id)));
        facts.sort(Comparator.comparingInt(ModuleSummaryContributor.Item::order));
        return new ModuleDetailDto(toDto(m, list), toDto(semester(userId, m.getSemesterId())),
                list.stream().map(this::toDto).toList(), facts);
    }

    /** Throws 404 unless the module belongs to the user. Used by assignments, study sessions, materials... */
    @Transactional(readOnly = true)
    public ModuleRef requireModule(UUID userId, UUID id) {
        return ref(module(userId, id));
    }

    @Transactional(readOnly = true)
    public Map<UUID, ModuleRef> moduleRefs(UUID userId) {
        return modules.findByUserIdOrderByCodeAsc(userId).stream().map(this::ref)
                .collect(Collectors.toMap(ModuleRef::id, Function.identity()));
    }

    // ---------- timetable ----------

    @Transactional
    public SlotDto addSlot(UUID userId, UUID moduleId, SlotRequest req) {
        StudyModule m = module(userId, moduleId);
        LectureSlot s = new LectureSlot();
        s.setUserId(userId);
        s.setModuleId(m.getId());
        apply(s, req);
        requireNoClash(userId, m.getSemesterId(), s, null);
        slots.save(s);
        return toDto(s);
    }

    @Transactional
    public SlotDto updateSlot(UUID userId, UUID slotId, SlotRequest req) {
        LectureSlot s = slots.findByIdAndUserId(slotId, userId).orElseThrow(() -> new NotFoundException("Class"));
        apply(s, req);
        requireNoClash(userId, module(userId, s.getModuleId()).getSemesterId(), s, slotId);
        return toDto(s);
    }

    @Transactional
    public void deleteSlot(UUID userId, UUID slotId) {
        slots.delete(slots.findByIdAndUserId(slotId, userId).orElseThrow(() -> new NotFoundException("Class")));
    }

    /** Dated classes of the active semester between two dates, for the timetable, Today page and calendar. */
    @Transactional(readOnly = true)
    public List<ClassDto> classes(UUID userId, LocalDate from, LocalDate to) {
        if (to.isBefore(from) || to.isAfter(from.plusDays(366))) {
            throw new BadRequestException("INVALID_RANGE", "Choose a range of at most one year");
        }
        Optional<Semester> active = semesters.findByUserIdAndActiveTrue(userId);
        if (active.isEmpty()) {
            return List.of();
        }
        Semester sem = active.get();
        Map<UUID, StudyModule> mods = modules.findByUserIdAndSemesterIdOrderByCodeAsc(userId, sem.getId()).stream()
                .collect(Collectors.toMap(StudyModule::getId, Function.identity()));
        List<Timetable.WeeklySlot> weekly = slots.findByModuleIdIn(mods.keySet()).stream()
                .map(s -> new Timetable.WeeklySlot(s, s.getDayOfWeek(), s.getStartTime(), s.getEndTime())).toList();
        return Timetable.occurrences(weekly, sem.getStartDate(), sem.getEndDate(), from, to).stream().map(o -> {
            LectureSlot s = (LectureSlot) o.ref();
            StudyModule m = mods.get(s.getModuleId());
            return new ClassDto(s.getId(), m.getId(), m.getCode(), m.getName(), m.getColor(), o.date(),
                    o.start(), o.end(), s.getType(), s.getVenue(), s.getLink(), s.isFixed());
        }).toList();
    }

    /** Minutes of class between two dates (used by the workload view). */
    @Transactional(readOnly = true)
    public long classMinutes(UUID userId, LocalDate from, LocalDate to) {
        return classes(userId, from, to).stream()
                .mapToLong(c -> java.time.Duration.between(c.startTime(), c.endTime()).toMinutes()).sum();
    }

    // ---------- helpers ----------

    private void requireNoClash(UUID userId, UUID semesterId, LectureSlot candidate, UUID ignoreId) {
        List<UUID> moduleIds = modules.findByUserIdAndSemesterIdOrderByCodeAsc(userId, semesterId).stream()
                .map(StudyModule::getId).toList();
        for (LectureSlot other : slots.findByModuleIdIn(moduleIds)) {
            if (other.getId().equals(ignoreId) || other == candidate) {
                continue;
            }
            if (Timetable.clash(candidate.getDayOfWeek(), candidate.getStartTime(), candidate.getEndTime(),
                    other.getDayOfWeek(), other.getStartTime(), other.getEndTime())) {
                StudyModule m = modules.findById(other.getModuleId()).orElseThrow();
                throw new ConflictException("TIMETABLE_CLASH", "This overlaps with " + m.getCode() + " ("
                        + other.getStartTime() + " - " + other.getEndTime() + ")");
            }
        }
    }

    private static void requireDates(LocalDate start, LocalDate end) {
        if (!end.isAfter(start)) {
            throw new BadRequestException("INVALID_DATES", "The end date must be after the start date");
        }
    }

    private static void apply(Semester s, SemesterRequest req) {
        s.setName(req.name().trim());
        s.setStartDate(req.startDate());
        s.setEndDate(req.endDate());
    }

    private static void apply(StudyModule m, ModuleRequest req) {
        m.setSemesterId(req.semesterId());
        m.setCode(req.code().trim().toUpperCase());
        m.setName(req.name().trim());
        m.setCredits(req.credits());
        m.setLecturer(req.lecturer() == null || req.lecturer().isBlank() ? null : req.lecturer().trim());
        if (req.color() != null) {
            m.setColor(req.color());
        }
    }

    private static void apply(LectureSlot s, SlotRequest req) {
        if (!req.endTime().isAfter(req.startTime())) {
            throw new BadRequestException("INVALID_TIMES", "The class must end after it starts");
        }
        s.setDayOfWeek(req.dayOfWeek().shortValue());
        s.setStartTime(req.startTime());
        s.setEndTime(req.endTime());
        s.setType(req.type() == null ? LectureSlot.Type.LECTURE : req.type());
        s.setVenue(blankToNull(req.venue()));
        s.setLink(blankToNull(req.link()));
        s.setFixed(req.fixed() == null || req.fixed());
    }

    private static String blankToNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private Semester semester(UUID userId, UUID id) {
        return semesters.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Semester"));
    }

    private StudyModule module(UUID userId, UUID id) {
        return modules.findByIdAndUserId(id, userId).orElseThrow(() -> new NotFoundException("Module"));
    }

    private ModuleRef ref(StudyModule m) {
        return new ModuleRef(m.getId(), m.getCode(), m.getName(), m.getColor(), m.getCredits(), m.getSemesterId());
    }

    private SemesterDto toDto(Semester s) {
        List<StudyModule> list = modules.findByUserIdAndSemesterIdOrderByCodeAsc(s.getUserId(), s.getId());
        BigDecimal credits = list.stream().map(StudyModule::getCredits).reduce(BigDecimal.ZERO, BigDecimal::add);
        long days = java.time.temporal.ChronoUnit.DAYS.between(s.getStartDate(), s.getEndDate());
        int totalWeeks = (int) Math.max(1, (days + 6) / 7);
        LocalDate today = clock.today();
        int week = today.isBefore(s.getStartDate()) ? 0
                : (int) Math.min(totalWeeks, java.time.temporal.ChronoUnit.DAYS.between(s.getStartDate(), today) / 7 + 1);
        return new SemesterDto(s.getId(), s.getName(), s.getStartDate(), s.getEndDate(), s.isActive(), s.isArchived(),
                list.size(), credits, week, totalWeeks);
    }

    private ModuleDto toDto(StudyModule m, List<LectureSlot> list) {
        double hours = list.stream()
                .mapToLong(s -> java.time.Duration.between(s.getStartTime(), s.getEndTime()).toMinutes()).sum() / 60.0;
        return new ModuleDto(m.getId(), m.getSemesterId(), m.getCode(), m.getName(), m.getCredits(), m.getLecturer(),
                m.getColor(), list.size(), hours);
    }

    private SlotDto toDto(LectureSlot s) {
        return new SlotDto(s.getId(), s.getModuleId(), s.getDayOfWeek(), s.getStartTime(), s.getEndTime(), s.getType(),
                s.getVenue(), s.getLink(), s.isFixed());
    }
}
