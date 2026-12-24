package com.dayora.finance.report;

import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionRequest;
import com.dayora.finance.transaction.service.CategoryService;
import com.dayora.finance.transaction.service.TransactionService;
import com.dayora.support.AbstractIntegrationTest;
import com.dayora.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;

/** Reports are cached (E00-09) but never stale. Runs with a real cache, unlike the other tests. */
@TestPropertySource(properties = "spring.cache.type=simple")
class ReportCacheIT extends AbstractIntegrationTest {

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));

    @Autowired
    TransactionService transactions;
    @Autowired
    CategoryService categories;
    @Autowired
    ReportService reports;
    @Autowired
    PlatformTransactionManager txManager;

    private void spend(UUID user, String amount) {
        Map<UUID, com.dayora.finance.transaction.domain.Category> all = categories.all(user);
        UUID leaf = all.values().stream().filter(c -> c.getParentId() != null).findFirst().orElseThrow().getId();
        transactions.create(user, new TransactionRequest(Transaction.Type.EXPENSE, new BigDecimal(amount), null, null,
                leaf, null, null, null, "Lunch", null));
    }

    @Test
    void aReportReadWhileAnExpenseIsBeingSavedIsNotKept() throws Exception {
        UUID user = TestUsers.register(mvc).id();
        new TransactionTemplate(txManager).executeWithoutResult(t -> {
            spend(user, "500");
            // another request opens the report before this expense is committed
            CompletableFuture.runAsync(() -> assertThat(reports.byCategory(user, today, today).total())
                    .isEqualByComparingTo("0")).join();
        });
        assertThat(reports.byCategory(user, today, today).total()).isEqualByComparingTo("500");
    }

    @Test
    void anotherPersonsExpenseDoesNotEmptyMyCache() throws Exception {
        UUID me = TestUsers.register(mvc).id();
        UUID other = TestUsers.register(mvc).id();
        Object first = reports.byCategory(me, today, today);
        assertThat(reports.byCategory(me, today, today)).isSameAs(first);
        spend(other, "10");
        assertThat(reports.byCategory(me, today, today)).isSameAs(first);
        spend(me, "20");
        assertThat(reports.byCategory(me, today, today).total()).isEqualByComparingTo("20");
    }
}
