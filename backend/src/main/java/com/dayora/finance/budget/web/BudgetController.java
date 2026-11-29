package com.dayora.finance.budget.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetDto;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetRequest;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetUpdateRequest;
import com.dayora.finance.budget.dto.BudgetDtos.SuggestionDto;
import com.dayora.finance.budget.service.BudgetService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Budgets")
@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgets;

    public BudgetController(BudgetService budgets) {
        this.budgets = budgets;
    }

    @GetMapping
    public List<BudgetDto> list() {
        return budgets.list(CurrentUser.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BudgetDto create(@Valid @RequestBody BudgetRequest req) {
        return budgets.create(CurrentUser.id(), req);
    }

    @PatchMapping("/{id}")
    public BudgetDto update(@PathVariable UUID id, @Valid @RequestBody BudgetUpdateRequest req) {
        return budgets.update(CurrentUser.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        budgets.delete(CurrentUser.id(), id);
    }

    @GetMapping("/suggestions")
    public List<SuggestionDto> suggestions() {
        return budgets.suggestions(CurrentUser.id());
    }
}
