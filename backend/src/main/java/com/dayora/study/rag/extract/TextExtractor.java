package com.dayora.study.rag.extract;

import com.dayora.finance.smartentry.ocr.OcrEngine;
import com.dayora.study.material.domain.LectureMaterial;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.xml.sax.Attributes;
import org.xml.sax.helpers.DefaultHandler;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * E12-02 text extraction with Apache Tika (PDFs are read by Apache PDFBox inside Tika). Page numbers are kept:
 * Tika marks every PDF page and every slide with a {@code div}, and the text is collected per marker.
 * Word documents have no fixed pages, so they are cut into pages of about {@value #WORDS_PER_PAGE} words.
 * Images go through the OCR engine of smart expense entry (Tesseract) when it is installed.
 */
@Component
public class TextExtractor {

    static final int WORDS_PER_PAGE = 450;
    private static final Set<String> PAGE_CLASSES = Set.of("page", "slide-content");
    private static final Set<String> BLOCKS = Set.of("p", "div", "li", "h1", "h2", "h3", "h4", "h5", "h6", "tr",
            "br", "title");

    private final Parser parser = new AutoDetectParser();
    private final ObjectProvider<OcrEngine> ocr;

    public TextExtractor(ObjectProvider<OcrEngine> ocr) {
        this.ocr = ocr;
    }

    public List<PageText> extract(byte[] bytes, String contentType, LectureMaterial.Kind kind) throws IOException {
        if (kind == LectureMaterial.Kind.IMAGE) {
            OcrEngine engine = ocr.getIfAvailable();
            if (engine == null || !engine.available()) {
                throw new IOException("Text recognition (OCR) is not installed, so images cannot be read");
            }
            return paginate(clean(engine.read(bytes)));
        }
        PageHandler handler = new PageHandler();
        Metadata metadata = new Metadata();
        metadata.set(Metadata.CONTENT_TYPE, contentType);
        try (InputStream in = new ByteArrayInputStream(bytes)) {
            parser.parse(in, handler, metadata, new ParseContext());
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("The file could not be read: " + e.getMessage(), e);
        }
        List<PageText> pages = handler.pages();
        if (kind == LectureMaterial.Kind.DOCUMENT || pages.size() <= 1) {
            String all = String.join("\n", pages.stream().map(PageText::text).toList());
            return kind == LectureMaterial.Kind.DOCUMENT ? paginate(all) : pages;
        }
        return pages;
    }

    /** Cuts text without real pages into pages of about {@value #WORDS_PER_PAGE} words, at paragraph ends. */
    static List<PageText> paginate(String text) {
        List<PageText> pages = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return pages;
        }
        StringBuilder page = new StringBuilder();
        int words = 0;
        for (String paragraph : text.split("\n")) {
            int count = paragraph.isBlank() ? 0 : paragraph.trim().split("\\s+").length;
            if (words > 0 && words + count > WORDS_PER_PAGE) {
                pages.add(new PageText(pages.size() + 1, page.toString().strip()));
                page.setLength(0);
                words = 0;
            }
            page.append(paragraph).append('\n');
            words += count;
        }
        if (!page.isEmpty() && !page.toString().isBlank()) {
            pages.add(new PageText(pages.size() + 1, page.toString().strip()));
        }
        return pages;
    }

    /** Removes characters PostgreSQL text cannot hold and squeezes white space, keeping line breaks. */
    static String clean(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replace('\u0000', ' ').replaceAll("[\\p{Cntrl}&&[^\n\t]]", " ")
                // words broken over two lines with a hyphen
                .replaceAll("(\\p{L})-\\n(\\p{Ll})", "$1$2")
                .replaceAll("[ \\t\\u00A0]+", " ")
                .replaceAll(" *\\n *", "\n")
                // a line wrapped inside a sentence continues in lower case: join it again
                .replaceAll("([^.!?:;\\n])\\n(?=[\\p{Ll}0-9(,])", "$1 ")
                .replaceAll("\\n{3,}", "\n\n");
        return t.strip();
    }

    /** SAX handler that starts a new page at every page or slide marker. */
    private static final class PageHandler extends DefaultHandler {

        private final List<PageText> pages = new ArrayList<>();
        private final StringBuilder current = new StringBuilder();
        private final StringBuilder loose = new StringBuilder();
        private int depth;
        private int pageDepth = -1;

        @Override
        public void startElement(String uri, String localName, String qName, Attributes atts) {
            depth++;
            String name = localName == null || localName.isEmpty() ? qName : localName;
            if ("div".equalsIgnoreCase(name) && PAGE_CLASSES.contains(String.valueOf(atts.getValue("class")))
                    && pageDepth < 0) {
                pageDepth = depth;
                current.setLength(0);
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            String name = localName == null || localName.isEmpty() ? qName : localName;
            if (BLOCKS.contains(name.toLowerCase())) {
                target().append('\n');
            }
            if (depth == pageDepth) {
                pages.add(new PageText(pages.size() + 1, clean(current.toString())));
                pageDepth = -1;
            }
            depth--;
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            target().append(ch, start, length);
        }

        @Override
        public void ignorableWhitespace(char[] ch, int start, int length) {
            target().append(' ');
        }

        private StringBuilder target() {
            return pageDepth >= 0 ? current : loose;
        }

        List<PageText> pages() {
            if (pages.isEmpty()) {
                String text = clean(loose.toString());
                return text.isEmpty() ? List.of() : List.of(new PageText(1, text));
            }
            return pages;
        }
    }
}
