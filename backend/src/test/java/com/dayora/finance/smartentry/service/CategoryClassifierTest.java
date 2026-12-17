package com.dayora.finance.smartentry.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryClassifierTest {

    private static final List<CategoryClassifier.Sample> SAMPLES = List.of(
            new CategoryClassifier.Sample("bus fare", "transport"),
            new CategoryClassifier.Sample("bus to campus", "transport"),
            new CategoryClassifier.Sample("train ticket", "transport"),
            new CategoryClassifier.Sample("pickme ride", "transport"),
            new CategoryClassifier.Sample("rice and curry lunch", "food"),
            new CategoryClassifier.Sample("kottu dinner", "food"),
            new CategoryClassifier.Sample("tea and short eats", "food"),
            new CategoryClassifier.Sample("printouts for lab", "stationery"),
            new CategoryClassifier.Sample("photocopy notes", "stationery"));

    @Test
    void ranksTheMostLikelyCategoryFirst() {
        CategoryClassifier model = CategoryClassifier.train(SAMPLES).orElseThrow();
        assertThat(model.samples()).isEqualTo(9);

        List<CategoryClassifier.Guess> guesses = model.predict("Bus home!", 3);
        assertThat(guesses).isNotEmpty();
        assertThat(guesses.get(0).label()).isEqualTo("transport");
        assertThat(guesses.get(0).confidence()).isBetween(0.5, 1.0);
        assertThat(guesses).isSortedAccordingTo((a, b) -> Double.compare(b.confidence(), a.confidence()));

        assertThat(model.predict("kottu", 1)).singleElement().extracting(CategoryClassifier.Guess::label).isEqualTo("food");
    }

    @Test
    void unknownWordsAndTooLittleDataGiveNothing() {
        CategoryClassifier model = CategoryClassifier.train(SAMPLES).orElseThrow();
        assertThat(model.predict("zzzz qqqq", 3)).isEmpty();
        assertThat(model.predict("   ", 3)).isEmpty();
        assertThat(CategoryClassifier.train(List.of(new CategoryClassifier.Sample("bus", "transport")))).isEmpty();
        assertThat(CategoryClassifier.train(List.of())).isEmpty();
    }
}
