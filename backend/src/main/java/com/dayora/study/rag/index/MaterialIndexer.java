package com.dayora.study.rag.index;

import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.storage.StorageService;
import com.dayora.study.material.service.MaterialService;
import com.dayora.study.material.service.MaterialService.MaterialSource;
import com.dayora.study.material.service.MaterialService.MaterialStoredEvent;
import com.dayora.study.material.service.MaterialTypes;
import com.dayora.study.rag.extract.Chunker;
import com.dayora.study.rag.extract.Chunker.Chunk;
import com.dayora.study.rag.extract.PageText;
import com.dayora.study.rag.extract.TextExtractor;
import com.dayora.study.rag.index.ChunkStore.IndexInfo;
import com.dayora.study.rag.index.ChunkStore.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * E12-02 / E12-03 indexing pipeline: read the file from S3, extract text with page numbers, chunk it, embed the
 * chunks with the Spring AI {@link EmbeddingModel} and store them in pgvector. Runs in the background after an
 * upload or a file replacement; deleting a material deletes its chunks (foreign key cascade).
 */
@Service
public class MaterialIndexer {

    private static final Logger log = LoggerFactory.getLogger(MaterialIndexer.class);
    private static final int EMBED_BATCH = 64;

    private final MaterialService materials;
    private final StorageService storage;
    private final TextExtractor extractor;
    private final Chunker chunker;
    private final EmbeddingModel embeddings;
    private final ChunkStore store;

    public MaterialIndexer(MaterialService materials, StorageService storage, TextExtractor extractor, Chunker chunker,
                           EmbeddingModel embeddings, ChunkStore store) {
        this.materials = materials;
        this.storage = storage;
        this.extractor = extractor;
        this.chunker = chunker;
        this.embeddings = embeddings;
        this.store = store;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onStored(MaterialStoredEvent event) {
        try {
            index(event.userId(), event.materialId());
        } catch (NotFoundException e) {
            // deleted again before the background job started
        }
    }

    /** Indexes one material now and returns its new status. Never throws for a bad file: the status says why. */
    public IndexInfo index(UUID userId, UUID materialId) {
        MaterialSource m = materials.source(userId, materialId);
        store.status(userId, materialId, Status.INDEXING, 0, 0, null);
        try {
            byte[] bytes = storage.read(userId, m.fileKey(), MaterialTypes.MAX_BYTES);
            List<PageText> pages = new ArrayList<>(extractor.extract(bytes, m.contentType(), m.kind()));
            List<Chunk> chunks = chunker.split(pages);
            if (chunks.isEmpty()) {
                store.replace(userId, materialId, m.moduleId(), List.of(), List.of());
                store.status(userId, materialId, Status.EMPTY, pages.size(), 0,
                        "No text found. Scanned pages need text recognition (OCR).");
            } else {
                List<float[]> vectors = new ArrayList<>();
                for (int i = 0; i < chunks.size(); i += EMBED_BATCH) {
                    vectors.addAll(embeddings.embed(chunks.subList(i, Math.min(chunks.size(), i + EMBED_BATCH))
                            .stream().map(Chunk::text).toList()));
                }
                store.replace(userId, materialId, m.moduleId(), chunks, vectors);
                store.status(userId, materialId, Status.READY, pages.size(), chunks.size(), null);
            }
        } catch (BadRequestException e) {
            store.status(userId, materialId, Status.FAILED, 0, 0, trim(e.getMessage()));
        } catch (Exception e) {
            log.warn("Indexing material {} failed: {}", materialId, e.toString());
            store.status(userId, materialId, Status.FAILED, 0, 0, trim(e.getMessage() == null
                    ? "The file could not be read" : e.getMessage()));
        }
        return store.info(userId, materialId).orElseThrow();
    }

    private static String trim(String s) {
        return s == null ? null : s.length() <= 300 ? s : s.substring(0, 297) + "...";
    }
}
