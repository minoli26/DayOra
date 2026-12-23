package com.dayora.study.rag.index;

import com.dayora.study.rag.extract.Chunker.Chunk;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * E12-02 / E12-03 storage of chunks, their pgvector embeddings and the index status of each material.
 * Plain JDBC, because JPA has no mapping for the {@code vector} type; every query is scoped by {@code user_id}.
 */
@Repository
public class ChunkStore {

    public enum Status { NONE, PENDING, INDEXING, READY, EMPTY, FAILED }

    public record IndexInfo(UUID materialId, Status status, int pages, int chunks, String error, Instant indexedAt) {
    }

    /** A chunk found by similarity search; {@code similarity} is 1 − cosine distance. */
    public record Hit(UUID chunkId, UUID materialId, String materialTitle, UUID moduleId, int seq, int pageFrom,
                      int pageTo, String content, double similarity) {
    }

    public record StoredChunk(UUID chunkId, UUID materialId, String materialTitle, UUID moduleId, int seq,
                              int pageFrom, int pageTo, String content) {
    }

    private final JdbcTemplate jdbc;

    public ChunkStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void status(UUID userId, UUID materialId, Status status, int pages, int chunks, String error) {
        jdbc.update("""
                insert into material_indexes (material_id, user_id, status, pages, chunks, error, indexed_at)
                select ?, ?, ?, ?, ?, ?, ? where exists (select 1 from lecture_materials where id = ? and user_id = ?)
                on conflict (material_id) do update set status = excluded.status, pages = excluded.pages,
                    chunks = excluded.chunks, error = excluded.error,
                    indexed_at = coalesce(excluded.indexed_at, material_indexes.indexed_at), updated_at = now()
                """, materialId, userId, status.name(), pages, chunks, error,
                status == Status.READY || status == Status.EMPTY ? Timestamp.from(Instant.now()) : null,
                materialId, userId);
    }

    public Optional<IndexInfo> info(UUID userId, UUID materialId) {
        return jdbc.query("select * from material_indexes where material_id = ? and user_id = ?", (rs, i) -> info(rs),
                materialId, userId).stream().findFirst();
    }

    public List<IndexInfo> infos(UUID userId) {
        return jdbc.query("select * from material_indexes where user_id = ?", (rs, i) -> info(rs), userId);
    }

    private static IndexInfo info(java.sql.ResultSet rs) throws java.sql.SQLException {
        Timestamp at = rs.getTimestamp("indexed_at");
        return new IndexInfo(rs.getObject("material_id", UUID.class), Status.valueOf(rs.getString("status")),
                rs.getInt("pages"), rs.getInt("chunks"), rs.getString("error"), at == null ? null : at.toInstant());
    }

    /** Replaces all chunks of a material in one transaction (re-index on replace, E12-03). */
    @Transactional
    public void replace(UUID userId, UUID materialId, UUID moduleId, List<Chunk> chunks, List<float[]> vectors) {
        // two indexing runs of the same file (upload event and a manual "index now") must not interleave
        jdbc.query("select pg_advisory_xact_lock(hashtext(?))", rs -> null, materialId.toString());
        jdbc.update("delete from document_chunks where material_id = ? and user_id = ?", materialId, userId);
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            Chunk c = chunks.get(i);
            rows.add(new Object[]{userId, materialId, moduleId, c.seq(), c.pageFrom(), c.pageTo(), c.text(),
                    c.tokens(), literal(vectors.get(i))});
        }
        jdbc.batchUpdate("""
                insert into document_chunks (user_id, material_id, module_id, seq, page_from, page_to, content,
                    token_count, embedding) values (?, ?, ?, ?, ?, ?, ?, ?, ?::vector)
                """, rows);
    }

    /**
     * Nearest chunks by cosine distance (HNSW index). {@code moduleId} and {@code materialIds} narrow the search;
     * null means everything the user has.
     */
    public List<Hit> search(UUID userId, float[] query, UUID moduleId, List<UUID> materialIds, int limit) {
        StringBuilder sql = new StringBuilder("""
                select c.id, c.material_id, m.title, c.module_id, c.seq, c.page_from, c.page_to, c.content,
                       1 - (c.embedding <=> ?::vector) as similarity
                from document_chunks c join lecture_materials m on m.id = c.material_id
                where c.user_id = ?""");
        List<Object> args = new ArrayList<>();
        String vector = literal(query);
        args.add(vector);
        args.add(userId);
        if (moduleId != null) {
            sql.append(" and c.module_id = ?");
            args.add(moduleId);
        }
        if (materialIds != null && !materialIds.isEmpty()) {
            sql.append(" and c.material_id = any(?)");
            args.add(materialIds.toArray(UUID[]::new));
        }
        sql.append(" order by c.embedding <=> ?::vector limit ?");
        args.add(vector);
        args.add(limit);
        return jdbc.query(sql.toString(), (rs, i) -> new Hit(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getString(3), rs.getObject(4, UUID.class), rs.getInt(5), rs.getInt(6), rs.getInt(7),
                rs.getString(8), rs.getDouble(9)), args.toArray());
    }

    /** Chunks of the given materials (or the whole module) in reading order. */
    public List<StoredChunk> chunks(UUID userId, UUID moduleId, List<UUID> materialIds) {
        StringBuilder sql = new StringBuilder("""
                select c.id, c.material_id, m.title, c.module_id, c.seq, c.page_from, c.page_to, c.content
                from document_chunks c join lecture_materials m on m.id = c.material_id where c.user_id = ?""");
        List<Object> args = new ArrayList<>(List.of(userId));
        if (moduleId != null) {
            sql.append(" and c.module_id = ?");
            args.add(moduleId);
        }
        if (materialIds != null && !materialIds.isEmpty()) {
            sql.append(" and c.material_id = any(?)");
            args.add(materialIds.toArray(UUID[]::new));
        }
        sql.append(" order by m.week_no nulls last, m.created_at, c.seq");
        return jdbc.query(sql.toString(), (rs, i) -> new StoredChunk(rs.getObject(1, UUID.class),
                rs.getObject(2, UUID.class), rs.getString(3), rs.getObject(4, UUID.class), rs.getInt(5),
                rs.getInt(6), rs.getInt(7), rs.getString(8)), args.toArray());
    }

    /** pgvector text form: [0.1,0.2,...] */
    static String literal(float[] v) {
        StringBuilder sb = new StringBuilder(v.length * 8).append('[');
        for (int i = 0; i < v.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
