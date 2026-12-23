package com.dayora.study.rag;

import com.lowagie.text.Document;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;

/** Small lecture PDFs for tests. */
public final class RagFixtures {

    public static final String[] NORMALISATION = {
            "Normalisation is the process of organising the columns and tables of a relational database to reduce "
                    + "data redundancy and improve data integrity.",
            "A primary key is a column or set of columns that uniquely identifies each row in a table.",
            "A foreign key is a column that refers to the primary key of another table and links the two tables.",
            "First normal form (1NF) requires that every column holds atomic values and that there are no "
                    + "repeating groups.",
            "Second normal form (2NF) is reached when a table is in 1NF and every non-key column depends on the "
                    + "whole primary key.",
            "Third normal form (3NF) is reached when a table is in 2NF and no non-key column depends on another "
                    + "non-key column.",
            "A transitive dependency is a dependency in which a non-key column depends on another non-key column.",
            "Denormalisation is the deliberate addition of redundant data to speed up reads in reporting systems."};

    private RagFixtures() {
    }

    /** One page per string array. */
    public static byte[] pdf(String[]... pages) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4);
        PdfWriter.getInstance(doc, out);
        doc.open();
        boolean first = true;
        for (String[] page : pages) {
            if (!first) {
                doc.newPage();
            }
            first = false;
            for (String p : page) {
                doc.add(new Paragraph(p));
            }
        }
        doc.close();
        return out.toByteArray();
    }
}
