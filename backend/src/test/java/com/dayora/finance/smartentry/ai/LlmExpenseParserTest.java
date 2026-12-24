package com.dayora.finance.smartentry.ai;

import com.dayora.finance.transaction.domain.Transaction;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LlmExpenseParserTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 14);

    @Test
    void readsAStrictJsonReplyEvenInsideACodeFence() {
        String reply = """
                ```json
                {"type":"EXPENSE","amount":850,"date":"2026-12-13","merchant":"Barista",
                 "paymentMethod":"card","category":"Food > Tea time & snacks","description":"Coffee and cake"}
                ```""";
        LlmExpenseParser.Result r = LlmExpenseParser.fromJson(reply, TODAY).orElseThrow();
        assertThat(r.parsed().type()).isEqualTo(Transaction.Type.EXPENSE);
        assertThat(r.parsed().amount()).isEqualByComparingTo("850.00");
        assertThat(r.parsed().date()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(r.parsed().paymentMethod()).isEqualTo(Transaction.PaymentMethod.CARD);
        assertThat(r.parsed().description()).isEqualTo("coffee and cake");
        assertThat(r.categoryName()).isEqualTo("Food > Tea time & snacks");
    }

    @Test
    void dropsBadValuesInsteadOfGuessing() {
        String reply = """
                {"type":"INCOME","amount":-5,"date":"2027-01-01","paymentMethod":"CHEQUE","category":null,"merchant":"null"}""";
        LlmExpenseParser.Result r = LlmExpenseParser.fromJson(reply, TODAY).orElseThrow();
        assertThat(r.parsed().type()).isEqualTo(Transaction.Type.INCOME);
        assertThat(r.parsed().amount()).isNull();
        assertThat(r.parsed().date()).isNull();
        assertThat(r.parsed().warnings()).hasSize(1);
        assertThat(r.parsed().paymentMethod()).isNull();
        assertThat(r.parsed().merchant()).isNull();
        assertThat(r.categoryName()).isNull();
    }

    @Test
    void ignoresRepliesThatAreNotJson() {
        assertThat(LlmExpenseParser.fromJson("I can't help with that.", TODAY)).isEmpty();
        assertThat(LlmExpenseParser.fromJson("{not json}", TODAY)).isEmpty();
        assertThat(LlmExpenseParser.fromJson(null, TODAY)).isEmpty();
    }

    @Test
    void isOffWithoutAnApiKeyAndListsCategoriesInThePrompt() {
        LlmExpenseParser off = new LlmExpenseParser(org.mockito.Mockito.mock(com.dayora.ai.llm.LlmGateway.class), 2048);
        assertThat(off.enabled()).isFalse();
        assertThat(off.parse(java.util.UUID.randomUUID(), "lunch 400", TODAY, List.of("Food > Lunch"))).isEmpty();
        assertThat(LlmExpenseParser.systemPrompt(TODAY, List.of("Food > Lunch", "Transport > Bus")))
                .contains("Today is 2026-12-14").contains("Food > Lunch\nTransport > Bus");
    }
}
