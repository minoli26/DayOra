package com.dayora.account;

import com.dayora.account.AccountService.AccountDeleted;
import com.dayora.common.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.UUID;

/** Removes the files of deleted accounts. If storage is down, the job tries again every hour until it worked. */
@Component
public class FileCleanup {

    private static final Logger log = LoggerFactory.getLogger(FileCleanup.class);

    private final StorageService storage;
    private final JdbcTemplate jdbc;

    public FileCleanup(StorageService storage, JdbcTemplate jdbc) {
        this.storage = storage;
        this.jdbc = jdbc;
    }

    @Async
    @TransactionalEventListener
    public void onDeleted(AccountDeleted e) {
        clean(e.userId());
    }

    @Scheduled(cron = "${dayora.jobs.file-cleanup:0 15 * * * *}", zone = "${dayora.timezone:Asia/Colombo}")
    public void retry() {
        jdbc.queryForList("select owner_id from pending_file_deletions order by created_at limit 100", UUID.class)
                .forEach(this::clean);
    }

    private void clean(UUID owner) {
        try {
            int files = storage.deleteAll(owner);
            jdbc.update("delete from pending_file_deletions where owner_id = ?", owner);
            log.info("Deleted {} files of account {}", files, owner);
        } catch (RuntimeException ex) {
            log.warn("Files of account {} could not be deleted yet: {}", owner, ex.getMessage());
        }
    }
}
