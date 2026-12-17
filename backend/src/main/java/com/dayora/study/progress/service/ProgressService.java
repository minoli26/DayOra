package com.dayora.study.progress.service;

import com.dayora.common.exception.BadRequestException;
import com.dayora.study.academic.service.AcademicService;
import com.dayora.study.academic.service.AcademicService.ModuleDto;
import com.dayora.study.academic.service.AcademicService.SemesterDto;
import com.dayora.study.assessment.service.AssessmentService;
import com.dayora.study.assessment.service.AssessmentService.ScoreDto;
import com.dayora.study.progress.domain.GradeBand;
import com.dayora.study.progress.domain.ModuleResult;
import com.dayora.study.progress.repository.GradeBandRepository;
import com.dayora.study.progress.repository.ModuleResultRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Module progress (E14-01), GPA (E14-02) and predicted GPA / required grades (E14-03). */
@Service
public class ProgressService {

    private final GradeBandRepository bands;
    private final ModuleResultRepository results;
    private final AcademicService academic;
    private final AssessmentService assessments;

    public ProgressService(GradeBandRepository bands, ModuleResultRepository results, AcademicService academic,
                           AssessmentService assessments) {
        this.bands = bands;
        this.results = results;
        this.academic = academic;
        this.assessments = assessments;
    }

    // ---------- DTOs ----------

    public record BandDto(@NotBlank @Size(max = 4) String letter,
                          @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal minMark,
                          @NotNull @DecimalMin("0") @DecimalMax("4.5") BigDecimal points) {
    }

    public record ResultRequest(@Size(max = 4) String letter, @DecimalMin("0") @DecimalMax("100") BigDecimal mark) {
    }

    public record ExpectedGrade(@NotNull UUID moduleId, @NotBlank String letter) {
    }

    public record PredictRequest(List<@Valid ExpectedGrade> expected,
                                 @DecimalMin("0") @DecimalMax("4.5") BigDecimal targetGpa) {
    }

    public record ModuleTag(UUID id, String code, String name, String color) {
    }

    public record ScoreItem(String kind, UUID id, String title, Instant date, BigDecimal percent, BigDecimal weight) {
    }

    public record ResultDto(String letter, BigDecimal points, BigDecimal mark) {
    }

    public record ModuleProgress(ModuleTag module, UUID semesterId, BigDecimal credits, List<ScoreItem> scores,
                                 BigDecimal currentAverage, BigDecimal gradedWeight, String currentLetter,
                                 String trend, ResultDto result) {
    }

    public record SemesterGpa(UUID id, String name, boolean active, BigDecimal gpa, BigDecimal credits,
                              BigDecimal gradedCredits) {
    }

    public record GpaSummary(List<SemesterGpa> semesters, BigDecimal cumulativeGpa, BigDecimal totalCredits) {
    }

    public record Prediction(BigDecimal semesterGpa, BigDecimal cumulativeGpa, BigDecimal targetGpa,
                             BigDecimal requiredPoints, String requiredLetter, Boolean achievable,
                             BigDecimal remainingCredits) {
    }

    // ---------- grade scale ----------

    /** The user's scale, or the default scale until they edit it. */
    @Transactional(readOnly = true)
    public List<BandDto> scale(UUID userId) {
        List<GradeBand> list = bands.findByUserIdOrderByMinMarkDesc(userId);
        if (list.isEmpty()) {
            return GpaMath.DEFAULT_SCALE.stream().map(b -> new BandDto(b.letter(), b.minMark(), b.points())).toList();
        }
        return list.stream().map(b -> new BandDto(b.getLetter(), b.getMinMark(), b.getPoints())).toList();
    }

    @Transactional
    public List<BandDto> replaceScale(UUID userId, List<BandDto> req) {
        if (req == null || req.isEmpty()) {
            throw new BadRequestException("EMPTY_SCALE", "Add at least one grade");
        }
        Set<String> letters = new HashSet<>();
        for (BandDto b : req) {
            if (!letters.add(b.letter().trim().toUpperCase())) {
                throw new BadRequestException("DUPLICATE_GRADE", "Each letter can appear only once");
            }
        }
        if (req.stream().noneMatch(b -> b.minMark().signum() == 0)) {
            throw new BadRequestException("SCALE_GAP", "One grade must start from 0 marks");
        }
        return save(userId, req);
    }

    @Transactional
    public List<BandDto> resetScale(UUID userId) {
        return replaceScale(userId, GpaMath.DEFAULT_SCALE.stream()
                .map(b -> new BandDto(b.letter(), b.minMark(), b.points())).toList());
    }

    private List<BandDto> save(UUID userId, List<BandDto> req) {
        bands.deleteByUserId(userId);
        bands.flush();
        for (BandDto b : req) {
            GradeBand g = new GradeBand();
            g.setUserId(userId);
            g.setLetter(b.letter().trim());
            g.setMinMark(b.minMark());
            g.setPoints(b.points());
            bands.save(g);
        }
        bands.flush();
        return bands.findByUserIdOrderByMinMarkDesc(userId).stream()
                .map(b -> new BandDto(b.getLetter(), b.getMinMark(), b.getPoints())).toList();
    }

    private List<GpaMath.Band> bandsOf(UUID userId) {
        return scale(userId).stream().map(b -> new GpaMath.Band(b.letter(), b.minMark(), b.points())).toList();
    }

    // ---------- module progress (E14-01) ----------

    @Transactional(readOnly = true)
    public List<ModuleProgress> modules(UUID userId) {
        List<GpaMath.Band> scale = bandsOf(userId);
        Map<UUID, ModuleResult> byModule = results.findByUserId(userId).stream()
                .collect(Collectors.toMap(ModuleResult::getModuleId, Function.identity()));
        Map<UUID, List<ScoreDto>> scores = assessments.scores(userId, null).stream()
                .collect(Collectors.groupingBy(ScoreDto::moduleId));
        return academic.listModules(userId, null).stream()
                .map(m -> progress(m, scores.getOrDefault(m.id(), List.of()), byModule.get(m.id()), scale)).toList();
    }

    private ModuleProgress progress(ModuleDto m, List<ScoreDto> scores, ModuleResult result, List<GpaMath.Band> scale) {
        List<ScoreDto> sorted = scores.stream().sorted(Comparator.comparing(ScoreDto::date)).toList();
        BigDecimal avg = GpaMath.weightedAverage(sorted.stream()
                .map(s -> new GpaMath.Weighted(s.percent(), s.weight())).toList());
        BigDecimal graded = sorted.stream().map(ScoreDto::weight).reduce(BigDecimal.ZERO, BigDecimal::add);
        String letter = GpaMath.letterFor(avg, scale).map(GpaMath.Band::letter).orElse(null);
        return new ModuleProgress(new ModuleTag(m.id(), m.code(), m.name(), m.color()), m.semesterId(), m.credits(),
                sorted.stream().map(s -> new ScoreItem(s.kind(), s.id(), s.title(), s.date(), s.percent(), s.weight()))
                        .toList(), avg, graded, letter,
                GpaMath.trend(sorted.stream().map(ScoreDto::percent).toList()),
                result == null ? null : new ResultDto(result.getLetter(), result.getPoints(), result.getMark()));
    }

    // ---------- results and GPA (E14-02) ----------

    @Transactional
    public ModuleProgress setResult(UUID userId, UUID moduleId, ResultRequest req) {
        ModuleDto m = moduleDto(userId, moduleId);
        List<GpaMath.Band> scale = bandsOf(userId);
        GpaMath.Band band;
        if (req.letter() != null && !req.letter().isBlank()) {
            band = GpaMath.byLetter(req.letter().trim(), scale).orElseThrow(() ->
                    new BadRequestException("UNKNOWN_GRADE", "That grade is not in your grade scale"));
        } else if (req.mark() != null) {
            band = GpaMath.letterFor(req.mark(), scale).orElseThrow(() ->
                    new BadRequestException("UNKNOWN_GRADE", "No grade covers this mark"));
        } else {
            throw new BadRequestException("GRADE_REQUIRED", "Enter a letter grade or a final mark");
        }
        ModuleResult r = results.findByUserIdAndModuleId(userId, moduleId).orElseGet(() -> {
            ModuleResult n = new ModuleResult();
            n.setUserId(userId);
            n.setModuleId(moduleId);
            return n;
        });
        r.setLetter(band.letter());
        r.setPoints(band.points());
        r.setMark(req.mark());
        results.save(r);
        return progress(m, assessments.scores(userId, moduleId), r, scale);
    }

    @Transactional
    public void clearResult(UUID userId, UUID moduleId) {
        academic.requireModule(userId, moduleId);
        results.findByUserIdAndModuleId(userId, moduleId).ifPresent(results::delete);
    }

    @Transactional(readOnly = true)
    public GpaSummary gpa(UUID userId) {
        Map<UUID, ModuleResult> byModule = results.findByUserId(userId).stream()
                .collect(Collectors.toMap(ModuleResult::getModuleId, Function.identity()));
        List<SemesterGpa> semesters = new ArrayList<>();
        List<GpaMath.Graded> all = new ArrayList<>();
        for (SemesterDto s : academic.listSemesters(userId)) {
            List<ModuleDto> mods = academic.listModules(userId, s.id());
            List<GpaMath.Graded> graded = graded(mods, byModule);
            all.addAll(graded);
            semesters.add(new SemesterGpa(s.id(), s.name(), s.active(), GpaMath.gpa(graded), s.totalCredits(),
                    graded.stream().map(GpaMath.Graded::credits).reduce(BigDecimal.ZERO, BigDecimal::add)));
        }
        return new GpaSummary(semesters, GpaMath.gpa(all),
                all.stream().map(GpaMath.Graded::credits).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    // ---------- predictions (E14-03) ----------

    @Transactional(readOnly = true)
    public Prediction predict(UUID userId, PredictRequest req) {
        List<GpaMath.Band> scale = bandsOf(userId);
        Map<UUID, ModuleResult> byModule = results.findByUserId(userId).stream()
                .collect(Collectors.toMap(ModuleResult::getModuleId, Function.identity()));
        List<GpaMath.Graded> done = new ArrayList<>();
        for (SemesterDto s : academic.listSemesters(userId)) {
            done.addAll(graded(academic.listModules(userId, s.id()), byModule));
        }
        List<ModuleDto> current = academic.listModules(userId, null);
        Map<UUID, ModuleDto> currentById = current.stream().collect(Collectors.toMap(ModuleDto::id, Function.identity()));

        Map<UUID, BigDecimal> expected = new HashMap<>();
        for (ExpectedGrade e : req.expected() == null ? List.<ExpectedGrade>of() : req.expected()) {
            if (!currentById.containsKey(e.moduleId()) || byModule.containsKey(e.moduleId())) {
                continue;
            }
            expected.put(e.moduleId(), GpaMath.byLetter(e.letter(), scale).orElseThrow(() ->
                    new BadRequestException("UNKNOWN_GRADE", "Grade " + e.letter() + " is not in your scale")).points());
        }
        List<GpaMath.Graded> semester = new ArrayList<>(graded(current, byModule));
        expected.forEach((id, pts) -> semester.add(new GpaMath.Graded(pts, currentById.get(id).credits())));
        List<GpaMath.Graded> cumulative = new ArrayList<>(done);
        expected.forEach((id, pts) -> cumulative.add(new GpaMath.Graded(pts, currentById.get(id).credits())));

        BigDecimal remaining = current.stream().filter(m -> !byModule.containsKey(m.id())).map(ModuleDto::credits)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal required = null;
        String letter = null;
        Boolean achievable = null;
        if (req.targetGpa() != null) {
            required = GpaMath.requiredPoints(req.targetGpa(), done, remaining);
            BigDecimal max = scale.stream().map(GpaMath.Band::points).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            if (required == null) {
                BigDecimal now = GpaMath.gpa(done);
                achievable = now != null && now.compareTo(req.targetGpa()) >= 0;
            } else {
                achievable = required.compareTo(max) <= 0;
                BigDecimal floor = required.max(BigDecimal.ZERO);
                letter = achievable ? GpaMath.lowestLetterAtLeast(floor, scale).map(GpaMath.Band::letter).orElse(null)
                        : null;
            }
        }
        return new Prediction(GpaMath.gpa(semester), GpaMath.gpa(cumulative), req.targetGpa(), required, letter,
                achievable, remaining);
    }

    // ---------- helpers ----------

    private static List<GpaMath.Graded> graded(List<ModuleDto> modules, Map<UUID, ModuleResult> results) {
        return modules.stream().filter(m -> results.containsKey(m.id()))
                .map(m -> new GpaMath.Graded(results.get(m.id()).getPoints(), m.credits())).toList();
    }

    private ModuleDto moduleDto(UUID userId, UUID moduleId) {
        AcademicService.ModuleRef ref = academic.requireModule(userId, moduleId);
        return academic.listModules(userId, ref.semesterId()).stream().filter(m -> m.id().equals(moduleId))
                .findFirst().orElseThrow();
    }
}
