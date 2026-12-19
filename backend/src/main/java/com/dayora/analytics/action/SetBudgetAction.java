package com.dayora.analytics.action;

import com.dayora.finance.budget.domain.Budget;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetRequest;
import com.dayora.finance.budget.dto.BudgetDtos.BudgetUpdateRequest;
import com.dayora.finance.budget.service.BudgetService;
import com.dayora.insight.domain.Insight;
import com.dayora.insight.service.InsightActionHandler;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Creates the suggested weekly budget of a rising category, or changes the existing one (E23-02). */
@Component
class SetBudgetAction implements InsightActionHandler {

    private final BudgetService budgets;

    SetBudgetAction(BudgetService budgets) {
        this.budgets = budgets;
    }

    @Override
    public String kind() {
        return "SET_BUDGET";
    }

    @Override
    public void act(UUID userId, Insight insight, JsonNode snapshot) {
        UUID category = UUID.fromString(snapshot.get("categoryId").asText());
        BigDecimal amount = snapshot.get("suggestedBudget").decimalValue();
        budgets.list(userId).stream()
                .filter(b -> b.active() && b.period() == Budget.Period.WEEKLY && category.equals(b.categoryId()))
                .findFirst().ifPresentOrElse(
                        b -> budgets.update(userId, b.id(), new BudgetUpdateRequest(amount, null, null)),
                        () -> budgets.create(userId, new BudgetRequest(category, Budget.Period.WEEKLY, amount, false)));
    }
}
