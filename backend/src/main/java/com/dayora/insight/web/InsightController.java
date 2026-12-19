package com.dayora.insight.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.service.InsightService;
import com.dayora.insight.service.InsightService.InsightDto;
import com.dayora.insight.service.InsightService.RuleDto;
import com.dayora.insight.service.PrioritisationService;
import com.dayora.insight.service.PrioritisationService.RankedDto;
import com.dayora.insight.service.ReservationService;
import com.dayora.insight.service.ReservationService.ReservationDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@Validated
@RequestMapping("/api")
@Tag(name = "Insights")
public class InsightController {

    private final InsightService insights;
    private final PrioritisationService priorities;
    private final ReservationService reservations;

    public InsightController(InsightService insights, PrioritisationService priorities,
                             ReservationService reservations) {
        this.insights = insights;
        this.priorities = priorities;
        this.reservations = reservations;
    }

    public record DismissRequest(boolean dismissed) {
    }

    public record FeedbackRequest(Boolean useful) {
    }

    public record RuleRequest(boolean enabled) {
    }

    @GetMapping("/insights")
    public List<InsightDto> feed(@RequestParam(required = false) String type,
                                 @RequestParam(required = false) Severity severity,
                                 @RequestParam(defaultValue = "false") boolean history) {
        return insights.feed(CurrentUser.id(), type, severity, history);
    }

    @PostMapping("/insights/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void seen() {
        insights.markSeen(CurrentUser.id());
    }

    @PostMapping("/insights/{id}/dismiss")
    public InsightDto dismiss(@PathVariable UUID id, @RequestBody DismissRequest req) {
        return insights.dismiss(CurrentUser.id(), id, req.dismissed());
    }

    @PostMapping("/insights/{id}/feedback")
    public InsightDto feedback(@PathVariable UUID id, @RequestBody FeedbackRequest req) {
        return insights.feedback(CurrentUser.id(), id, req.useful());
    }

    @PostMapping("/insights/{id}/act")
    public InsightDto act(@PathVariable UUID id) {
        return insights.act(CurrentUser.id(), id);
    }

    @GetMapping("/insights/priorities")
    public List<RankedDto> priorities(@RequestParam(defaultValue = "14") @Min(1) @Max(60) int days) {
        return priorities.rank(CurrentUser.id(), days);
    }

    @GetMapping("/insight-rules")
    public List<RuleDto> rules() {
        return insights.rules(CurrentUser.id());
    }

    @PutMapping("/insight-rules/{code}")
    public RuleDto setRule(@PathVariable String code, @RequestBody RuleRequest req) {
        return insights.setRule(CurrentUser.id(), code, req.enabled());
    }

    @GetMapping("/bill-reservations")
    public List<ReservationDto> reservations() {
        return reservations.list(CurrentUser.id());
    }

    @PostMapping("/bill-reservations/{billId}")
    public ReservationDto reserve(@PathVariable UUID billId) {
        return reservations.reserve(CurrentUser.id(), billId);
    }

    @DeleteMapping("/bill-reservations/{billId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable UUID billId) {
        reservations.release(CurrentUser.id(), billId);
    }
}
