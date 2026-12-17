package com.dayora.finance.smartentry.service;

import org.tribuo.Example;
import org.tribuo.Model;
import org.tribuo.MutableDataset;
import org.tribuo.Prediction;
import org.tribuo.classification.Label;
import org.tribuo.classification.LabelFactory;
import org.tribuo.classification.mnb.MultinomialNaiveBayesTrainer;
import org.tribuo.data.text.impl.TextFeatureExtractorImpl;
import org.tribuo.data.text.impl.TokenPipeline;
import org.tribuo.provenance.SimpleDataSourceProvenance;
import org.tribuo.util.tokens.impl.BreakIteratorTokenizer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * E08-03: a bag-of-words (unigrams + bigrams) multinomial naive Bayes model built with Tribuo. Labels are
 * category ids as strings. Immutable once trained, so it can be shared between threads.
 */
public final class CategoryClassifier {

    /** One training row: some text and the category it belongs to. */
    public record Sample(String text, String label) {
    }

    /** A ranked guess; {@code confidence} is the model's probability in [0, 1]. */
    public record Guess(String label, double confidence) {
    }

    private final Model<Label> model;
    private final TextFeatureExtractorImpl<Label> extractor;
    private final int samples;

    private CategoryClassifier(Model<Label> model, TextFeatureExtractorImpl<Label> extractor, int samples) {
        this.model = model;
        this.extractor = extractor;
        this.samples = samples;
    }

    /** Empty when there is nothing (or only one category) to learn from. */
    public static Optional<CategoryClassifier> train(List<Sample> samples) {
        TextFeatureExtractorImpl<Label> extractor = extractor();
        LabelFactory factory = new LabelFactory();
        MutableDataset<Label> data = new MutableDataset<>(new SimpleDataSourceProvenance("smart-entry", factory), factory);
        for (Sample s : samples) {
            String text = normalise(s.text());
            if (text.isEmpty() || s.label() == null) {
                continue;
            }
            Example<Label> ex = extractor.extract(new Label(s.label()), text);
            if (ex.size() > 0) {
                data.add(ex);
            }
        }
        if (data.size() == 0 || data.getOutputs().size() < 2) {
            return Optional.empty();
        }
        Model<Label> model = new MultinomialNaiveBayesTrainer().train(data);
        return Optional.of(new CategoryClassifier(model, extractor, data.size()));
    }

    /** Best guesses first; empty when no word of the text was seen during training. */
    public List<Guess> predict(String text, int limit) {
        String t = normalise(text);
        if (t.isEmpty()) {
            return List.of();
        }
        Example<Label> ex = extractor.extract(LabelFactory.UNKNOWN_LABEL, t);
        if (ex.size() == 0) {
            return List.of();
        }
        Prediction<Label> p;
        try {
            p = model.predict(ex);
        } catch (IllegalArgumentException noKnownFeatures) {
            return List.of();
        }
        List<Guess> out = new ArrayList<>();
        for (Map.Entry<String, Label> e : p.getOutputScores().entrySet()) {
            out.add(new Guess(e.getKey(), e.getValue().getScore()));
        }
        out.sort(Comparator.comparingDouble(Guess::confidence).reversed());
        return out.subList(0, Math.min(limit, out.size()));
    }

    public int samples() {
        return samples;
    }

    static String normalise(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static TextFeatureExtractorImpl<Label> extractor() {
        return new TextFeatureExtractorImpl<>(new TokenPipeline(new BreakIteratorTokenizer(Locale.ENGLISH), 2, true));
    }
}
