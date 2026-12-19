package com.dayora.insight;

import com.dayora.insight.domain.Insight.Severity;
import com.dayora.insight.domain.InsightRule;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the rules straight from a migration, so the unit tests check exactly what the database gets. */
public final class RuleFixtures {

    private static final Pattern VALUE = Pattern.compile("'((?:[^']|'')*)'|\\bNULL\\b");
    private static final int COLUMNS = 15;

    private RuleFixtures() {
    }

    public static Map<String, InsightRule> load(String migration) {
        String sql;
        try (InputStream in = RuleFixtures.class.getResourceAsStream("/db/migration/" + migration)) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
        sql = sql.substring(sql.indexOf("VALUES", sql.indexOf("INSERT INTO insight_rules")));
        sql = sql.substring(0, sql.indexOf(");"));
        List<String> values = new ArrayList<>();
        Matcher m = VALUE.matcher(sql);
        while (m.find()) {
            values.add(m.group(1) == null ? null : m.group(1).replace("''", "'"));
        }
        Map<String, InsightRule> out = new HashMap<>();
        for (int i = 0; i + COLUMNS <= values.size(); i += COLUMNS) {
            InsightRule r = new InsightRule();
            r.setCode(values.get(i));
            r.setType(values.get(i + 1));
            r.setFactSource(values.get(i + 4));
            r.setCondition(values.get(i + 5));
            r.setParams(values.get(i + 6));
            r.setSeverity(Severity.valueOf(values.get(i + 7)));
            r.setCriticalWhen(values.get(i + 8));
            r.setTitleTemplate(values.get(i + 9));
            r.setMessageTemplate(values.get(i + 10));
            r.setReasonTemplate(values.get(i + 11));
            out.put(r.getCode(), r);
        }
        return out;
    }
}
