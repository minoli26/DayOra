package com.dayora.assistant.tools;

import com.dayora.ai.llm.AiUsage;
import com.dayora.assistant.privacy.PrivacyFilter;
import com.dayora.common.domain.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * The tools of one request, bound to one user (E27-03). Records which tools ran and which changes were proposed, so
 * the answer can show its sources and the confirm buttons.
 */
public class UserTools {

    /** One tool call and a fingerprint of its result. */
    public record Call(String tool, List<String> args, String result) {
    }

    public record Proposal(String kind, Map<String, Object> payload, String summary) {
    }

    private final AssistantToolbox box;
    private final UUID userId;
    private final List<String> used = new ArrayList<>();
    private final List<Proposal> proposals = new ArrayList<>();
    private final List<Call> calls = new ArrayList<>();
    private List<String> names;

    UserTools(AssistantToolbox box, UUID userId) {
        this.box = box;
        this.userId = userId;
    }

    public List<String> used() {
        return List.copyOf(used);
    }

    public List<Proposal> proposals() {
        return List.copyOf(proposals);
    }

    public List<Call> calls() {
        return List.copyOf(calls);
    }

    /**
     * Runs the same questions again and tells whether every result is still the same, so an answer written from them
     * is still true (E27-06). Tools that propose a change are never repeated.
     */
    public boolean stillTrue(List<Call> earlier) {
        for (Call c : earlier) {
            List<String> a = c.args();
            switch (c.tool()) {
                case "spending" -> getSpendingSummary(Integer.parseInt(a.get(0)));
                case "safe-to-spend" -> getSafeToSpend();
                case "affordability" -> checkAffordability(Double.parseDouble(a.get(0)), a.get(1));
                case "calendar" -> findFreeTime(a.get(0), Integer.parseInt(a.get(1)), Integer.parseInt(a.get(2)));
                case "deadlines" -> getUpcomingDeadlines(Integer.parseInt(a.get(0)));
                default -> {
                    return false;
                }
            }
            if (!c.equals(calls.get(calls.size() - 1))) {
                return false;
            }
        }
        return true;
    }

    private String answer(String tool, String result, Object... args) {
        List<String> a = new ArrayList<>();
        for (Object o : args) {
            a.add(o == null ? null : o.toString());
        }
        calls.add(new Call(tool, a, AiUsage.key(userId, result)));
        return out(result);
    }

    /** Tool results go to the model: from now on they pass the privacy filter (E27-05). */
    public void privacy(List<String> userNames) {
        this.names = List.copyOf(userNames);
    }

    private String out(String s) {
        return names == null ? s : PrivacyFilter.clean(s, names).text();
    }

    private void use(String name) {
        if (!used.contains(name)) {
            used.add(name);
        }
    }

    @Tool(description = "Total spending and the biggest categories over the last N days (1-90).")
    public String getSpendingSummary(@ToolParam(description = "Number of days back, 1-90") int days) {
        use("spending");
        return answer("spending", box.spendingSummary(userId, days), days);
    }

    @Tool(description = "How much the user can safely spend per day until the next income, after bills and savings.")
    public String getSafeToSpend() {
        use("safe-to-spend");
        return answer("safe-to-spend", box.safeToSpend(userId));
    }

    @Tool(description = "Checks whether the user can afford a purchase now. Always use this for 'can I afford' questions; "
            + "never decide it yourself.")
    public String checkAffordability(@ToolParam(description = "Price in LKR") double amount,
                                     @ToolParam(description = "What it is, e.g. headphones", required = false) String item) {
        use("affordability");
        if (amount <= 0) {
            return "The amount must be more than 0.";
        }
        return answer("affordability", box.affordability.check(userId, BigDecimal.valueOf(amount), item).summary(),
                amount, item);
    }

    @Tool(description = "Free time in the user's calendar, between classes, shifts and events.")
    public String findFreeTime(@ToolParam(description = "First day, ISO date yyyy-MM-dd; today when empty", required = false) String from,
                               @ToolParam(description = "Number of days, 1-7") int days,
                               @ToolParam(description = "Shortest useful slot in minutes, e.g. 60") int minMinutes) {
        use("calendar");
        LocalDate start;
        try {
            start = from == null || from.isBlank() ? null : LocalDate.parse(from.strip());
        } catch (RuntimeException e) {
            start = null;
        }
        return answer("calendar", box.freeTime(userId, start, days, minMinutes), from, days, minMinutes);
    }

    @Tool(description = "Assignments, exams, tasks and bills due in the next N days (1-30).")
    public String getUpcomingDeadlines(@ToolParam(description = "Number of days ahead, 1-30") int days) {
        use("deadlines");
        return answer("deadlines", box.deadlines(userId, days), days);
    }

    @Tool(description = "Proposes recording an expense. Nothing is saved until the user presses Confirm.")
    public String proposeExpense(@ToolParam(description = "Amount in LKR") double amount,
                                 @ToolParam(description = "Category name, e.g. Food or Transport", required = false) String category,
                                 @ToolParam(description = "Short note, e.g. lunch", required = false) String note) {
        use("add-expense");
        return out(expense(BigDecimal.valueOf(amount), category, note));
    }

    public String expense(BigDecimal amount, String category, String note) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(new BigDecimal("10000000")) > 0) {
            return "The amount must be between Rs. 0.01 and Rs. 10,000,000.";
        }
        var cat = box.category(userId, category);
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("amount", amount.setScale(2, java.math.RoundingMode.HALF_UP));
        p.put("categoryId", cat == null ? null : cat.getId().toString());
        p.put("category", cat == null ? null : cat.getName());
        p.put("note", note == null ? null : note.strip().substring(0, Math.min(200, note.strip().length())));
        String summary = "Add expense " + Money.rs(amount) + (cat == null ? "" : " · " + cat.getName())
                + (note == null || note.isBlank() ? "" : " · " + p.get("note"));
        proposals.add(new Proposal("ADD_EXPENSE", p, summary));
        return "Proposed: " + summary + ". Press Confirm below to save it, or Cancel.";
    }

    @Tool(description = "Proposes a personal task or reminder. Nothing is saved until the user presses Confirm.")
    public String proposeTask(@ToolParam(description = "What to do, at most 150 characters") String title,
                              @ToolParam(description = "Due date, ISO yyyy-MM-dd", required = false) String dueDate) {
        use("add-task");
        LocalDate due;
        try {
            due = dueDate == null || dueDate.isBlank() ? null : LocalDate.parse(dueDate.strip());
        } catch (RuntimeException e) {
            due = null;
        }
        return out(task(title, due));
    }

    public String task(String title, LocalDate due) {
        if (title == null || title.isBlank()) {
            return "The task needs a title.";
        }
        String t = title.strip().substring(0, Math.min(150, title.strip().length()));
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("title", t);
        p.put("dueDate", due == null ? null : due.toString());
        String summary = "Add task \"" + t + "\"" + (due == null ? "" : " due " + due);
        proposals.add(new Proposal("ADD_TASK", p, summary));
        return "Proposed: " + summary + ". Press Confirm below to save it, or Cancel.";
    }
}
