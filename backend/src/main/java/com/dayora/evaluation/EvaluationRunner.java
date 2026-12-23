package com.dayora.evaluation;

import com.dayora.analytics.SpendingHistory;
import com.dayora.analytics.math.Expense;
import com.dayora.auth.UserDirectory;
import com.dayora.cashflow.CashFlowSettings;
import com.dayora.common.time.AppClock;
import com.dayora.timemoney.service.TimeMoneyService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * E30-05 / E30-06: {@code docker compose run --rm backend --evaluate[=email]} prints a Markdown report of the ML and
 * forecast evaluation for one account (the demo by default) and the insight usefulness of all users (counts only).
 * Nothing is changed.
 */
@Component
@Order(20)
class EvaluationRunner implements ApplicationRunner {

    private final UserDirectory users;
    private final SpendingHistory spending;
    private final TimeMoneyService timeMoney;
    private final JdbcTemplate jdbc;
    private final AppClock clock;
    private final ApplicationContext context;

    EvaluationRunner(UserDirectory users, SpendingHistory spending, TimeMoneyService timeMoney, JdbcTemplate jdbc,
                     AppClock clock, ApplicationContext context) {
        this.users = users;
        this.spending = spending;
        this.timeMoney = timeMoney;
        this.jdbc = jdbc;
        this.clock = clock;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption("evaluate")) {
            return;
        }
        List<String> v = args.getOptionValues("evaluate");
        String email = v == null || v.isEmpty() || v.get(0).isBlank() ? "demo@dayora.lk" : v.get(0);
        UUID userId = users.findByEmail(email).map(UserDirectory.UserSummary::id)
                .orElseThrow(() -> new IllegalStateException("No account " + email + "; run --demo-seed first"));
        System.out.println(report(userId));
        System.exit(SpringApplication.exit(context, () -> 0));
    }

    String report(UUID userId) {
        StringBuilder md = new StringBuilder("# DayOra evaluation report\n\n");
        LocalDate today = clock.today();
        md.append("Generated ").append(today).append(" from the account's own data. ")
                .append("The demo account uses generated data, so these numbers show that the methods work; ")
                .append("they are not results of real students.\n\n");

        List<Expense> exp = spending.last(userId, 180);
        Map<LocalDate, BigDecimal> daily = new TreeMap<>();
        exp.forEach(e -> daily.merge(e.date(), e.amount(), BigDecimal::add));
        LocalDate first = daily.isEmpty() ? today : ((TreeMap<LocalDate, BigDecimal>) daily).firstKey();
        var bt = Evaluation.backtest(daily, first, today.minusDays(1), 28, CashFlowSettings.DEFAULT_FACTOR.doubleValue());
        md.append("## 1. Daily spending forecast (E22, exponential smoothing)\n\n")
                .append("Rolling-origin backtest: for each of the last 28 days the forecast only sees the days before it.\n\n")
                .append("| Method | MAE per day |\n|---|---|\n")
                .append(row("DayOra forecast (α = 0.30, weekday/weekend)", bt.forecastMae()))
                .append(row("Baseline: average of the previous 28 days", bt.meanBaselineMae()))
                .append(row("Baseline: same day last week", bt.lastWeekBaselineMae()))
                .append("\nTest days: ").append(bt.testDays()).append(". Beats both baselines: ")
                .append(bt.beatsBaselines() ? "yes" : "no").append(".\n\n");

        List<List<Double>> cats = new ArrayList<>(exp.stream().filter(e -> e.categoryId() != null)
                .collect(Collectors.groupingBy(Expense::categoryId,
                        Collectors.mapping(e -> e.amount().doubleValue(), Collectors.toList()))).values());
        md.append("## 2. Unusual expense detection (E23, z-score and Tukey fence)\n\n")
                .append("Each category with at least 9 expenses gets one injected anomaly (a multiple of its median, at ")
                .append("least Rs. 500); every real expense is checked against the others (leave-one-out). Real ")
                .append("expenses that are flagged count as false positives, although some may be genuinely unusual.\n\n")
                .append("| Injected size | Recall | Precision | False-positive rate |\n|---|---|---|---|\n");
        for (double k : new double[]{2, 3, 5}) {
            var d = Evaluation.detection(cats, k);
            md.append("| ").append(fmt(k, 0)).append(" × median | ").append(pct(d.recall())).append(" (")
                    .append(d.caught()).append("/").append(d.injected()).append(") | ").append(pct(d.precision()))
                    .append(" | ").append(pct1(d.falsePositiveRate())).append(" (").append(d.realFlagged()).append("/")
                    .append(d.real()).append(") |\n");
        }

        var model = timeMoney.overview(userId).model();
        md.append("\n## 3. Weekly spending model (E25, linear regression on busyness)\n\n");
        if (model == null || model.evaluation() == null) {
            md.append("Not enough complete weeks for a hold-out evaluation.\n\n");
        } else {
            var e = model.evaluation();
            md.append("Trained on ").append(e.trainWeeks()).append(" weeks, tested on the last ").append(e.testWeeks())
                    .append(".\n\n| Method | MAE per week |\n|---|---|\n")
                    .append(row("Model: spending = a + b × busyness (R² " + fmt(model.r2(), 2) + ")", e.mae()))
                    .append(row("Baseline: average week", e.baselineMae()))
                    .append("\nBeats the baseline: ").append(e.beatsBaseline() ? "yes" : "no").append(".\n\n");
        }

        md.append("## 4. Insight usefulness (E21, all users, counts only)\n\n")
                .append("| Insight type | Shown | Rated | Rated useful | Acted on | Dismissed |\n|---|---|---|---|---|---|\n");
        jdbc.query("""
                select type, count(*), count(useful), count(*) filter (where useful),
                       count(*) filter (where status = 'ACTED'), count(*) filter (where status = 'DISMISSED')
                from insights group by type order by count(*) desc""", rs -> {
            int rated = rs.getInt(3);
            md.append("| ").append(rs.getString(1)).append(" | ").append(rs.getInt(2)).append(" | ").append(rated)
                    .append(" | ").append(rated == 0 ? "–" : pct((double) rs.getInt(4) / rated)).append(" | ")
                    .append(rs.getInt(5)).append(" | ").append(rs.getInt(6)).append(" |\n");
        });
        md.append("\nUsefulness is the share of rated insights marked useful; insights nobody rated are not counted.\n");
        return md.toString();
    }

    private static String row(String name, double mae) {
        return "| " + name + " | " + (Double.isNaN(mae) ? "–" : "Rs. " + String.format(Locale.ROOT, "%,.0f", mae)) + " |\n";
    }

    private static String pct(double v) {
        return Double.isNaN(v) ? "–" : String.format(Locale.ROOT, "%.0f%%", v * 100);
    }

    private static String pct1(double v) {
        return Double.isNaN(v) ? "–" : String.format(Locale.ROOT, "%.1f%%", v * 100);
    }

    private static String fmt(double v, int digits) {
        return String.format(Locale.ROOT, "%." + digits + "f", v);
    }
}
