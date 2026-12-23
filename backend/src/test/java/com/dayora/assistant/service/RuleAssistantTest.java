package com.dayora.assistant.service;

import com.dayora.assistant.tools.UserTools;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RuleAssistantTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);

    @Test
    void amountsAreReadInTheUsualWays() {
        assertThat(RuleAssistant.amount("can i afford headphones for rs. 8,500?")).isEqualByComparingTo("8500");
        assertThat(RuleAssistant.amount("can i buy a phone for 45k")).isEqualByComparingTo("45000");
        assertThat(RuleAssistant.amount("add expense lkr 450.50 for lunch")).isEqualByComparingTo("450.50");
        assertThat(RuleAssistant.amount("how much did i spend")).isNull();
    }

    @Test
    void questionsGoToTheRightTool() {
        UserTools t = mock(UserTools.class);
        when(t.checkAffordability(anyDouble(), any())).thenReturn("afford");
        when(t.getSpendingSummary(anyInt())).thenReturn("spending");
        when(t.getSafeToSpend()).thenReturn("safe");
        when(t.findFreeTime(any(), anyInt(), anyInt())).thenReturn("free");
        when(t.getUpcomingDeadlines(anyInt())).thenReturn("due");

        assertThat(RuleAssistant.answer("Can I afford headphones for Rs. 8,500?", t, TODAY)).isEqualTo("afford");
        verify(t).checkAffordability(8500.0, "headphones");
        assertThat(RuleAssistant.answer("How much did I spend this month?", t, TODAY)).isEqualTo("spending");
        verify(t).getSpendingSummary(23);
        assertThat(RuleAssistant.answer("How much can I spend today?", t, TODAY)).isEqualTo("safe");
        assertThat(RuleAssistant.answer("When am I free tomorrow?", t, TODAY)).isEqualTo("free");
        verify(t).findFreeTime("2026-12-24", 1, 60);
        assertThat(RuleAssistant.answer("What is due this week?", t, TODAY)).isEqualTo("due");
        verify(t).getUpcomingDeadlines(7);
    }

    @Test
    void changesAreOnlyProposed() {
        UserTools t = mock(UserTools.class);
        when(t.expense(any(BigDecimal.class), any(), any())).thenReturn("proposed expense");
        when(t.task(any(), any())).thenReturn("proposed task");
        assertThat(RuleAssistant.answer("Add expense Rs. 450 for lunch", t, TODAY)).isEqualTo("proposed expense");
        verify(t).expense(new BigDecimal("450"), "lunch", "lunch");
        assertThat(RuleAssistant.answer("Remind me to call the bank tomorrow", t, TODAY)).isEqualTo("proposed task");
        verify(t).task("Call the bank", TODAY.plusDays(1));
    }

    @Test
    void anythingElseGetsTheHelpText() {
        UserTools t = mock(UserTools.class);
        assertThat(RuleAssistant.answer("Write me a poem", t, TODAY)).isEqualTo(RuleAssistant.HELP);
        assertThat(RuleAssistant.answer("Can I afford it?", t, TODAY)).contains("How much does it cost");
        verifyNoInteractions(t);
        
    }
}
