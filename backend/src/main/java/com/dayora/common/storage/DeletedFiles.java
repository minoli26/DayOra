package com.dayora.common.storage;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Deletes stored files that no row uses any more. The database queues them (V35) together with the change that dropped
 * them, so nothing is deleted for a change that was rolled back, and nothing is forgotten while storage is down.
 */
@Component
public class DeletedFiles {

    private static final Logger log = LoggerFactory.getLogger(DeletedFiles.class);
    private static final int BATCH = 200;

    private final StorageService storage;
    private final JdbcTemplate jdbc;

    public DeletedFiles(StorageService storage, JdbcTemplate jdbc) {
        this.storage = storage;
        this.jdbc = jdbc;
    }

    /** @return number of files deleted */
    @Scheduled(cron = "${dayora.jobs.deleted-files:30 * * * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public int run() {
        List<String> keys = jdbc.queryForList("select file_key from stored_file_deletions order by created_at limit ?",
                String.class, BATCH);
        int deleted = 0;
        for (String key : keys) {
            if (!inUse(key)) {
                try {
                    storage.remove(key);
                    deleted++;
                } catch (RuntimeException e) {
                    log.warn("Stored files can't be deleted now, trying again later: {}", e.getMessage());
                    return deleted;
                }
            }
            jdbc.update("delete from stored_file_deletions where file_key = ?", key);
        }
        return deleted;
    }

    /** The same upload can be attached a second time. */
    private boolean inUse(String key) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from transactions where receipt_key = ?)
                    or exists (select 1 from savings_goals where image_key = ?)
                    or exists (select 1 from flashcards where image_key = ?)
                    or exists (select 1 from lecture_materials where file_key = ?)""", Boolean.class, key, key, key, key));
    }
}
