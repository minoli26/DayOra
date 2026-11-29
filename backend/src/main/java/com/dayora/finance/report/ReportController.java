package com.dayora.finance.report;

import com.dayora.auth.UserDirectory;
import com.dayora.common.security.CurrentUser;
import com.dayora.common.time.AppClock;
import com.dayora.finance.report.ReportDtos.CashflowReport;
import com.dayora.finance.report.ReportDtos.CategoryReport;
import com.dayora.finance.report.ReportDtos.Granularity;
import com.dayora.finance.report.ReportDtos.Heatmap;
import com.dayora.finance.report.ReportDtos.MonthComparison;
import com.dayora.finance.report.ReportDtos.TrendReport;
import com.dayora.finance.transaction.domain.Transaction;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionFilter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** Reports & analytics (E07-01 .. E07-06). Dates default to the current month. */
@Tag(name = "Reports")
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reports;
    private final ExportService exports;
    private final UserDirectory users;
    private final AppClock clock;

    public ReportController(ReportService reports, ExportService exports, UserDirectory users, AppClock clock) {
        this.reports = reports;
        this.exports = exports;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping("/by-category")
    public CategoryReport byCategory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.byCategory(CurrentUser.id(), from(from), to(to));
    }

    @GetMapping("/trend")
    public TrendReport trend(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "DAY") Granularity granularity) {
        return reports.trend(CurrentUser.id(), from(from), to(to), granularity);
    }

    @GetMapping("/month-comparison")
    public MonthComparison monthComparison(@RequestParam(required = false) String month) {
        YearMonth ym;
        try {
            ym = month == null || month.isBlank() ? YearMonth.from(clock.today()) : YearMonth.parse(month);
        } catch (java.time.format.DateTimeParseException e) {
            throw new com.dayora.common.exception.BadRequestException("INVALID_MONTH", "Use the format yyyy-MM");
        }
        return reports.monthComparison(CurrentUser.id(), ym);
    }

    @GetMapping("/heatmap")
    public Heatmap heatmap(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId) {
        LocalDate f = from == null ? clock.today().minusDays(89) : from;
        return reports.heatmap(CurrentUser.id(), f, to(to), categoryId);
    }

    @GetMapping("/income-vs-expense")
    public CashflowReport incomeVsExpense(@RequestParam(defaultValue = "6") int months) {
        return reports.cashflow(CurrentUser.id(), months);
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> pdf(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        UUID userId = CurrentUser.id();
        String name = users.summaries(List.of(userId)).values().stream().findFirst()
                .map(UserDirectory.UserSummary::name).orElse(null);
        LocalDate f = from(from);
        LocalDate t = to(to);
        return file(exports.reportPdf(userId, name, f, t), MediaType.APPLICATION_PDF,
                "dayora-report-" + f + "-to-" + t + ".pdf");
    }

    /** CSV respects the same filters as GET /api/transactions. */
    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> csv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Transaction.Type type,
            @RequestParam(required = false) UUID walletId,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String q) {
        var filter = new TransactionFilter(from, to, categoryId, type, walletId, minAmount, maxAmount, q);
        return file(exports.transactionsCsv(CurrentUser.id(), filter), new MediaType("text", "csv"),
                "dayora-transactions-" + clock.today() + ".csv");
    }

    private LocalDate from(LocalDate from) {
        return from == null ? clock.today().withDayOfMonth(1) : from;
    }

    private LocalDate to(LocalDate to) {
        return to == null ? clock.today() : to;
    }

    private static ResponseEntity<byte[]> file(byte[] body, MediaType type, String name) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build()
                        .toString())
                .body(body);
    }
}
