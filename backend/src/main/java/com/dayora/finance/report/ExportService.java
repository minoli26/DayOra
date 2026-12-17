package com.dayora.finance.report;

import com.dayora.common.domain.Money;
import com.dayora.common.time.AppClock;
import com.dayora.finance.report.ReportDtos.CashflowReport;
import com.dayora.finance.report.ReportDtos.CategoryReport;
import com.dayora.finance.report.ReportDtos.CategorySlice;
import com.dayora.finance.report.ReportDtos.Granularity;
import com.dayora.finance.report.ReportDtos.MonthCashflow;
import com.dayora.finance.report.ReportDtos.TrendPoint;
import com.dayora.finance.report.ReportDtos.TrendReport;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionDto;
import com.dayora.finance.transaction.dto.TransactionDtos.TransactionFilter;
import com.dayora.finance.transaction.service.TransactionService;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/** PDF report and CSV transaction export (E07-06). */
@Service
public class ExportService {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Color BRAND = new Color(15, 118, 110);
    private static final Color GRID = new Color(226, 232, 240);
    private static final Font H1 = new Font(Font.HELVETICA, 20, Font.BOLD, BRAND);
    private static final Font H2 = new Font(Font.HELVETICA, 13, Font.BOLD, new Color(30, 41, 59));
    private static final Font BODY = new Font(Font.HELVETICA, 10, Font.NORMAL, new Color(51, 65, 85));
    private static final Font BOLD = new Font(Font.HELVETICA, 10, Font.BOLD, new Color(30, 41, 59));
    private static final Font MUTED = new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(100, 116, 139));

    private final ReportService reports;
    private final TransactionService transactions;
    private final AppClock clock;

    public ExportService(ReportService reports, TransactionService transactions, AppClock clock) {
        this.reports = reports;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** CSV of transactions with exactly the same filters as the history screen. */
    public byte[] transactionsCsv(UUID userId, TransactionFilter filter) {
        List<TransactionDto> rows = transactions.searchAll(userId, filter);
        StringBuilder sb = new StringBuilder("﻿"); // BOM so Excel opens UTF-8 correctly
        sb.append("Date,Type,Amount (LKR),Category,Sub-category,Wallet,To wallet,Payment method,Income type,Merchant,Note\n");
        for (TransactionDto t : rows) {
            String category = t.parentCategoryName() != null ? t.parentCategoryName() : t.categoryName();
            String sub = t.parentCategoryName() != null ? t.categoryName() : null;
            sb.append(String.join(",", List.of(
                    csv(t.occurredAt().atZone(clock.zone()).format(TS)), csv(t.type().name()),
                    t.amount().toPlainString(), csv(category), csv(sub), csv(t.walletName()), csv(t.toWalletName()),
                    csv(t.paymentMethod() == null ? null : t.paymentMethod().name()),
                    csv(t.incomeType() == null ? null : t.incomeType().name()), csv(t.merchant()), csv(t.note()))))
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** PDF with a summary, a category bar chart, a spending trend chart and summary tables. */
    public byte[] reportPdf(UUID userId, String userName, LocalDate from, LocalDate to) {
        CategoryReport categories = reports.byCategory(userId, from, to);
        boolean daily = to.toEpochDay() - from.toEpochDay() <= 62;
        TrendReport trend = reports.trend(userId, from, to, daily ? Granularity.DAY : Granularity.MONTH);
        CashflowReport cashflow = reports.cashflow(userId, 6);
        BigDecimal income = transactions.searchAll(userId, new TransactionFilter(from, to, null,
                        com.dayora.finance.transaction.domain.Transaction.Type.INCOME, null, null, null, null))
                .stream().map(TransactionDto::amount).reduce(Money.ZERO, BigDecimal::add);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        PdfWriter writer = PdfWriter.getInstance(doc, out);
        doc.addTitle("DayOra spending report");
        doc.open();

        doc.add(new Paragraph("DayOra - Spending report", H1));
        doc.add(new Paragraph((userName == null ? "" : userName + "  |  ") + from + " to " + to
                + "  |  generated " + clock.zonedNow().format(TS), MUTED));
        doc.add(Chunk.NEWLINE);

        PdfPTable summary = new PdfPTable(4);
        summary.setWidthPercentage(100);
        BigDecimal expense = categories.total();
        summaryCell(summary, "Income", Money.rs(income));
        summaryCell(summary, "Expenses", Money.rs(expense));
        summaryCell(summary, "Net", Money.rs(income.subtract(expense)));
        summaryCell(summary, "Savings rate", ReportService.savingsRate(income, expense) + "%");
        doc.add(summary);

        doc.add(heading("Spending by category"));
        if (categories.slices().isEmpty()) {
            doc.add(new Paragraph("No expenses in this period.", BODY));
        } else {
            float chartTop = writer.getVerticalPosition(true) - 10;
            float chartHeight = drawCategoryBars(writer.getDirectContent(), categories.slices(), chartTop);
            doc.add(spacer(chartHeight + 15));
            PdfPTable table = new PdfPTable(new float[]{4, 2, 1, 1});
            table.setWidthPercentage(100);
            header(table, "Category", "Amount", "%", "Count");
            for (CategorySlice s : categories.slices()) {
                row(table, s.name(), Money.rs(s.amount()), s.percent() + "%", String.valueOf(s.count()));
            }
            doc.add(table);
        }

        doc.newPage();
        doc.add(heading(daily ? "Daily spending" : "Monthly spending"));
        float trendTop = writer.getVerticalPosition(true) - 10;
        doc.add(spacer(drawTrend(writer.getDirectContent(), trend, trendTop) + 15));
        if (trend.budgetLine() != null) {
            doc.add(new Paragraph("Red line: overall budget (" + Money.rs(trend.budgetLine())
                    + (daily ? " per day" : " per month") + ")", MUTED));
        }

        doc.add(heading("Income vs expenses (last 6 months)"));
        PdfPTable cash = new PdfPTable(new float[]{2, 2, 2, 2, 1.5f});
        cash.setWidthPercentage(100);
        header(cash, "Month", "Income", "Expenses", "Net", "Savings rate");
        for (MonthCashflow m : cashflow.months()) {
            row(cash, m.month(), Money.rs(m.income()), Money.rs(m.expense()), Money.rs(m.net()),
                    m.savingsRate() + "%");
        }
        doc.add(cash);
        doc.close();
        return out.toByteArray();
    }

    // ---------- PDF drawing helpers ----------

    /** Horizontal bars, one per category (max 10). Returns the height used. */
    private float drawCategoryBars(PdfContentByte cb, List<CategorySlice> slices, float top) {
        List<CategorySlice> list = slices.stream().limit(10).toList();
        BigDecimal max = list.get(0).amount();
        float left = 40 + 150;
        float width = PageSize.A4.getWidth() - left - 40 - 80;
        float barH = 14;
        float gap = 6;
        for (int i = 0; i < list.size(); i++) {
            CategorySlice s = list.get(i);
            float y = top - i * (barH + gap) - barH;
            float w = max.signum() == 0 ? 0 : (float) (width * s.amount().doubleValue() / max.doubleValue());
            cb.setColorFill(parse(s.color()));
            cb.rectangle(left, y, Math.max(w, 1), barH);
            cb.fill();
            text(cb, s.name(), 40, y + 3, 9, Element.ALIGN_LEFT);
            text(cb, Money.rs(s.amount()), left + w + 5, y + 3, 9, Element.ALIGN_LEFT);
        }
        return list.size() * (barH + gap);
    }

    /** Vertical bar chart of the trend with an optional budget line. Returns the height used. */
    private float drawTrend(PdfContentByte cb, TrendReport trend, float top) {
        float height = 200;
        float left = 70;
        float right = PageSize.A4.getWidth() - 40;
        float bottom = top - height;
        List<TrendPoint> points = trend.points();
        double max = points.stream().mapToDouble(p -> p.amount().doubleValue()).max().orElse(0);
        if (trend.budgetLine() != null) {
            max = Math.max(max, trend.budgetLine().doubleValue());
        }
        max = max <= 0 ? 1 : max * 1.1;
        cb.setColorStroke(GRID);
        cb.setLineWidth(0.5f);
        for (int i = 0; i <= 4; i++) {
            float y = bottom + height * i / 4;
            cb.moveTo(left, y);
            cb.lineTo(right, y);
            cb.stroke();
            text(cb, Money.rs(BigDecimal.valueOf(max * i / 4)), left - 5, y - 3, 7, Element.ALIGN_RIGHT);
        }
        float slot = (right - left) / Math.max(points.size(), 1);
        float barW = Math.max(slot * 0.7f, 1);
        cb.setColorFill(BRAND);
        for (int i = 0; i < points.size(); i++) {
            float h = (float) (height * points.get(i).amount().doubleValue() / max);
            cb.rectangle(left + i * slot + (slot - barW) / 2, bottom, barW, h);
        }
        cb.fill();
        int labelEvery = Math.max(1, points.size() / 12);
        for (int i = 0; i < points.size(); i += labelEvery) {
            text(cb, points.get(i).label(), left + i * slot + slot / 2, bottom - 10, 7, Element.ALIGN_CENTER);
        }
        if (trend.budgetLine() != null) {
            float y = bottom + (float) (height * trend.budgetLine().doubleValue() / max);
            cb.setColorStroke(new Color(220, 38, 38));
            cb.setLineWidth(1.2f);
            cb.moveTo(left, y);
            cb.lineTo(right, y);
            cb.stroke();
        }
        return height + 15;
    }

    private static void text(PdfContentByte cb, String s, float x, float y, float size, int align) {
        cb.beginText();
        try {
            cb.setFontAndSize(com.lowagie.text.pdf.BaseFont.createFont(), size);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        cb.setColorFill(new Color(51, 65, 85));
        cb.showTextAligned(align, s, x, y, 0);
        cb.endText();
    }

    private static Paragraph heading(String text) {
        Paragraph p = new Paragraph(text, H2);
        p.setSpacingBefore(16);
        p.setSpacingAfter(8);
        return p;
    }

    private static Paragraph spacer(float height) {
        Paragraph p = new Paragraph(" ");
        p.setSpacingAfter(height);
        return p;
    }

    private static void summaryCell(PdfPTable t, String label, String value) {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(GRID);
        cell.setPadding(8);
        cell.addElement(new Paragraph(label, MUTED));
        cell.addElement(new Paragraph(value, H2));
        t.addCell(cell);
    }

    private static void header(PdfPTable t, String... labels) {
        for (String l : labels) {
            PdfPCell c = new PdfPCell(new Phrase(l, BOLD));
            c.setBackgroundColor(new Color(241, 245, 249));
            c.setBorderColor(GRID);
            c.setPadding(5);
            t.addCell(c);
        }
    }

    private static void row(PdfPTable t, String... values) {
        for (String v : values) {
            PdfPCell c = new PdfPCell(new Phrase(v, BODY));
            c.setBorderColor(GRID);
            c.setPadding(5);
            t.addCell(c);
        }
    }

    private static Color parse(String hex) {
        try {
            return Color.decode(hex);
        } catch (RuntimeException e) {
            return BRAND;
        }
    }

    static String csv(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        // CSV injection guard: spreadsheet apps must not treat user text as a formula
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
