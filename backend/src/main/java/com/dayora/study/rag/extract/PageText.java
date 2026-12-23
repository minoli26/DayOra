package com.dayora.study.rag.extract;

/** The text of one page (PDF), slide (PowerPoint) or estimated page (Word, image). Pages count from 1. */
public record PageText(int page, String text) {
}
