/**
 * E12 lecture materials and AI quizzes, built as retrieval-augmented generation (RAG): uploaded files are turned
 * into text ({@code extract}), split into page-referenced chunks, embedded and stored in pgvector ({@code embed},
 * {@code index}); quizzes ({@code quiz}) and "Ask my notes" ({@code ask}) only use retrieved chunks.
 * Everything still works without an LLM key: questions and answers then come from the notes themselves.
 */
package com.dayora.study.rag;
