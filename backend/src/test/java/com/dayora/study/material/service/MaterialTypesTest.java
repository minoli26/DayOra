package com.dayora.study.material.service;

import com.dayora.study.material.domain.LectureMaterial;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MaterialTypesTest {

    @Test
    void acceptsPdfSlidesDocumentsAndImages() {
        assertThat(MaterialTypes.kindOf("application/pdf")).contains(LectureMaterial.Kind.PDF);
        assertThat(MaterialTypes.kindOf("application/vnd.openxmlformats-officedocument.presentationml.presentation"))
                .contains(LectureMaterial.Kind.SLIDES);
        assertThat(MaterialTypes.kindOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .contains(LectureMaterial.Kind.DOCUMENT);
        assertThat(MaterialTypes.kindOf("IMAGE/PNG")).contains(LectureMaterial.Kind.IMAGE);
        assertThat(MaterialTypes.kindOf("application/zip")).isEmpty();
        assertThat(MaterialTypes.kindOf(null)).isEmpty();
    }

    @Test
    void onlyPdfAndImagesArePreviewed() {
        assertThat(MaterialTypes.previewable(LectureMaterial.Kind.PDF)).isTrue();
        assertThat(MaterialTypes.previewable(LectureMaterial.Kind.IMAGE)).isTrue();
        assertThat(MaterialTypes.previewable(LectureMaterial.Kind.SLIDES)).isFalse();
    }

    @Test
    void titleFromFileName() {
        assertThat(MaterialService.stripExtension("Week 3 - Patterns.pptx")).isEqualTo("Week 3 - Patterns");
        assertThat(MaterialService.stripExtension("README")).isEqualTo("README");
    }
}
