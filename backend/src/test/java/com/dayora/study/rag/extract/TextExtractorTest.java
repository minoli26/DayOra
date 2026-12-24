package com.dayora.study.rag.extract;

import com.dayora.study.material.domain.LectureMaterial;
import com.dayora.study.rag.RagFixtures;
import com.dayora.support.OfficeFiles;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** E12-02 text extraction keeps page numbers. */
class TextExtractorTest {

    @SuppressWarnings("unchecked")
    private final TextExtractor extractor = new TextExtractor(mock(ObjectProvider.class));

    @Test
    void readsEveryPdfPageWithItsNumber() throws Exception {
        byte[] pdf = RagFixtures.pdf(new String[]{"Page one talks about primary keys."},
                new String[]{"Page two explains foreign keys."}, new String[]{"Page three covers 3NF."});
        List<PageText> pages = extractor.extract(pdf, "application/pdf", LectureMaterial.Kind.PDF);
        assertThat(pages).extracting(PageText::page).containsExactly(1, 2, 3);
        assertThat(pages.get(1).text()).contains("foreign keys");
        assertThat(pages.get(2).text()).contains("3NF").doesNotContain("primary");
    }

    @Test
    void readsWordAndPowerPointFiles() throws Exception {
        assertThat(extractor.extract(OfficeFiles.docx("A primary key is unique."),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", LectureMaterial.Kind.DOCUMENT))
                .singleElement().satisfies(p -> assertThat(p.text()).contains("A primary key is unique."));
        assertThat(extractor.extract(OfficeFiles.pptx("Third normal form"),
                "application/vnd.openxmlformats-officedocument.presentationml.presentation", LectureMaterial.Kind.SLIDES))
                .anySatisfy(p -> assertThat(p.text()).contains("Third normal form"));
    }

    @Test
    void imagesNeedOcr() {
        assertThatThrownBy(() -> extractor.extract(new byte[]{1, 2}, "image/png", LectureMaterial.Kind.IMAGE))
                .hasMessageContaining("OCR");
    }

    @Test
    void longTextWithoutPagesIsCutIntoPagesAtParagraphs() {
        String paragraph = "word ".repeat(200).strip();
        List<PageText> pages = TextExtractor.paginate(String.join("\n", paragraph, paragraph, paragraph, paragraph));
        assertThat(pages).hasSize(2);
        assertThat(pages.get(0).text().split("\\s+")).hasSize(400);
    }

    @Test
    void wrappedLinesAreJoinedButSentencesAndHeadingsStaySeparate() {
        assertThat(TextExtractor.clean("A binary tree has at most two children, called the left child and the\nright child.\nHeaps\nA heap is"))
                .isEqualTo("A binary tree has at most two children, called the left child and the right child.\nHeaps\nA heap is");
    }

    @Test
    void cleanRemovesNullCharactersAndJoinsHyphenatedWords() {
        assertThat(TextExtractor.clean("nor-\nmalisation\u0000 is   fun\n\n\n\nok")).isEqualTo("normalisation is fun\n\nok");
    }
}
