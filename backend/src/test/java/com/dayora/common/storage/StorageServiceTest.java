package com.dayora.common.storage;

import com.dayora.common.config.DayoraProperties;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** E00-10: presigned URLs, per-user prefix, size and type limits. Presigning works offline. */
class StorageServiceTest {

    private final UUID user = UUID.randomUUID();
    private S3Presigner presigner;
    private StorageService storage;

    @BeforeEach
    void setUp() {
        var props = new DayoraProperties("Asia/Colombo", "http://localhost:5173", List.of(),
                new DayoraProperties.Jwt("s", 15, 14),
                new DayoraProperties.Storage("dayora", "http://localhost:9000", "http://localhost:9000", "us-east-1",
                        "key", "secret", true, false, 10, 1024 * 1024, List.of("image/jpeg", "image/png")),
                new DayoraProperties.Cache(10), new DayoraProperties.Mail("x"));
        presigner = new StorageConfig().s3Presigner(props);
        storage = new StorageService(mock(S3Client.class), presigner, props,
                AppClock.fixed(Instant.parse("2026-11-28T06:00:00Z"), ZoneId.of("Asia/Colombo")));
    }

    @AfterEach
    void tearDown() {
        presigner.close();
    }

    @Test
    void presignedUploadUsesPerUserPrefix() {
        var upload = storage.presignUpload(user, "receipts", "my bill (1).jpg", "image/jpeg", 2048);

        assertThat(upload.key()).startsWith("users/" + user + "/receipts/").endsWith("-my_bill__1_.jpg");
        assertThat(upload.url()).startsWith("http://localhost:9000/dayora/users/" + user);
        assertThat(upload.url()).contains("X-Amz-Signature");
        assertThat(upload.method()).isEqualTo("PUT");
        assertThat(upload.headers()).containsEntry("Content-Type", "image/jpeg");
    }

    @Test
    void rejectsDisallowedType() {
        assertThatThrownBy(() -> storage.presignUpload(user, "receipts", "a.exe", "application/x-msdownload", 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not allowed");
    }

    @Test
    void rejectsTooLargeFile() {
        assertThatThrownBy(() -> storage.presignUpload(user, "receipts", "a.jpg", "image/jpeg", 5 * 1024 * 1024))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsInvalidFolder() {
        assertThatThrownBy(() -> storage.presignUpload(user, "../etc", "a.jpg", "image/jpeg", 10))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void cannotSignDownloadForAnotherUsersFile() {
        String otherKey = "users/" + UUID.randomUUID() + "/receipts/x.jpg";
        assertThatThrownBy(() -> storage.presignDownload(user, otherKey)).isInstanceOf(NotFoundException.class);
        assertThat(storage.ownsKey(user, "users/" + user + "/../" + UUID.randomUUID())).isFalse();
    }

    @Test
    void signsDownloadForOwnFile() {
        String key = "users/" + user + "/receipts/x.jpg";
        assertThat(storage.presignDownload(user, key)).contains(key).contains("X-Amz-Signature");
    }
}
