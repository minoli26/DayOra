package com.dayora.study.rag.quiz.service;

import com.dayora.study.rag.index.ChunkStore.StoredChunk;
import com.dayora.study.rag.quiz.domain.QuizQuestion.Kind;

import java.util.List;

/** A question before it is saved, with the chunk it came from. */
public record QuestionDraft(Kind kind, String prompt, List<String> options, Integer correctIndex, String answer,
                            String explanation, String topic, StoredChunk source, int page) {
}
