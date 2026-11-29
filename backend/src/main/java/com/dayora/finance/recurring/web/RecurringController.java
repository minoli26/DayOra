package com.dayora.finance.recurring.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.finance.recurring.dto.RecurringDtos.BillDto;
import com.dayora.finance.recurring.dto.RecurringDtos.CalendarEventDto;
import com.dayora.finance.recurring.dto.RecurringDtos.NextIncomeDto;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringDto;
import com.dayora.finance.recurring.dto.RecurringDtos.RecurringRequest;
import com.dayora.finance.recurring.dto.RecurringDtos.SettleRequest;
import com.dayora.finance.recurring.dto.RecurringDtos.UpcomingDto;
import com.dayora.finance.recurring.service.RecurringService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Tag(name = "Recurring payments")
@RestController
public class RecurringController {

    private final RecurringService recurring;

    public RecurringController(RecurringService recurring) {
        this.recurring = recurring;
    }

    @GetMapping("/api/recurring")
    public List<RecurringDto> list() {
        return recurring.list(CurrentUser.id());
    }

    @PostMapping("/api/recurring")
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringDto create(@Valid @RequestBody RecurringRequest req) {
        return recurring.create(CurrentUser.id(), req);
    }

    @PutMapping("/api/recurring/{id}")
    public RecurringDto update(@PathVariable UUID id, @Valid @RequestBody RecurringRequest req) {
        return recurring.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/api/recurring/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        recurring.delete(CurrentUser.id(), id);
    }

    @GetMapping("/api/recurring/next-income")
    public NextIncomeDto nextIncome() {
        return recurring.nextIncome(CurrentUser.id());
    }

    @GetMapping("/api/bills/upcoming")
    public UpcomingDto upcoming(@RequestParam(defaultValue = "30") int days) {
        return recurring.upcoming(CurrentUser.id(), Math.min(Math.max(days, 1), 120));
    }

    @GetMapping("/api/bills/calendar")
    public List<CalendarEventDto> calendar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return recurring.calendar(CurrentUser.id(), from, to);
    }

    @PostMapping("/api/bills/{id}/settle")
    public BillDto settle(@PathVariable UUID id, @Valid @RequestBody(required = false) SettleRequest req) {
        return recurring.settle(CurrentUser.id(), id, req);
    }

    @PostMapping("/api/bills/{id}/skip")
    public BillDto skip(@PathVariable UUID id) {
        return recurring.skip(CurrentUser.id(), id);
    }
}
