package com.dayora.study.rag.web;

import com.dayora.common.security.CurrentUser;
import com.dayora.study.material.service.MaterialService;
import com.dayora.study.rag.ask.NotesAnswerer;
import com.dayora.study.rag.ask.NotesAnswerer.Answer;
import com.dayora.study.rag.ask.NotesAnswerer.AskRequest;
import com.dayora.study.rag.ask.NotesAnswerer.SearchHit;
import com.dayora.study.rag.index.ChunkStore;
import com.dayora.study.rag.index.ChunkStore.IndexInfo;
import com.dayora.study.rag.index.ChunkStore.Status;
import com.dayora.study.rag.index.MaterialIndexer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Tag(name = "Lecture notes (RAG)")
@RestController
@RequestMapping("/api")
public class NotesController {

    private final MaterialService materials;
    private final MaterialIndexer indexer;
    private final ChunkStore store;
    private final NotesAnswerer answerer;

    public NotesController(MaterialService materials, MaterialIndexer indexer, ChunkStore store,
                           NotesAnswerer answerer) {
        this.materials = materials;
        this.indexer = indexer;
        this.store = store;
        this.answerer = answerer;
    }

    public record SearchRequest(@NotBlank @Size(max = 500) String query, UUID moduleId, Integer limit) {
    }

    @Operation(summary = "Index status of every material (E12-02)")
    @GetMapping("/materials/indexes")
    public List<IndexInfo> indexes(@RequestParam(required = false) UUID moduleId) {
        UUID user = CurrentUser.id();
        Map<UUID, IndexInfo> known = store.infos(user).stream()
                .collect(Collectors.toMap(IndexInfo::materialId, Function.identity()));
        return materials.ids(user, moduleId).stream()
                .map(id -> known.getOrDefault(id, new IndexInfo(id, Status.NONE, 0, 0, null, null))).toList();
    }

    @Operation(summary = "Extract, chunk and embed a material now (E12-02, E12-03)")
    @PostMapping("/materials/{id}/index")
    public IndexInfo index(@PathVariable UUID id) {
        return indexer.index(CurrentUser.id(), id);
    }

    @Operation(summary = "Similarity search over the lecture notes (E12-03)")
    @PostMapping("/notes/search")
    public List<SearchHit> search(@Valid @RequestBody SearchRequest req) {
        return answerer.search(CurrentUser.id(), req.query(), req.moduleId(), req.limit() == null ? 8 : req.limit());
    }

    @Operation(summary = "Ask my notes: an answer from the retrieved chunks only, with sources (E12-07)")
    @PostMapping("/notes/ask")
    public Answer ask(@Valid @RequestBody AskRequest req) {
        return answerer.ask(CurrentUser.id(), req);
    }
}
