package com.dayora.sync;

import com.dayora.sync.SyncService.Outcome;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** E28-04: the last change wins, and the user is told when it replaced something they had not seen. */
class SyncConflictTest {

    private static final Instant T = Instant.parse("2026-12-21T10:00:00Z");

    @Test
    void theLatestChangeWins() {
        assertThat(SyncService.resolve(T, T.plusSeconds(60), T.plusSeconds(10))).isEqualTo(Outcome.APPLIED);
        assertThat(SyncService.resolve(T, T.plusSeconds(60), null)).isEqualTo(Outcome.APPLIED);
        assertThat(SyncService.resolve(T, T.plusSeconds(60), T.minusSeconds(10))).isEqualTo(Outcome.REPLACED_NEWER);
        assertThat(SyncService.resolve(T, T.minusSeconds(1), T.minusSeconds(60))).isEqualTo(Outcome.KEPT_SERVER);
    }
}
