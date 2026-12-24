package com.dayora.common.storage;

import com.dayora.common.config.DayoraProperties;
import com.dayora.common.exception.BadRequestException;
import com.dayora.common.exception.NotFoundException;
import com.dayora.common.time.AppClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * File storage on S3 / MinIO (E00-10).
 * <ul>
 *     <li>Uploads and downloads use short-lived presigned URLs, so file bytes never pass through the API.</li>
 *     <li>Every key lives under {@code users/<userId>/}, and a user can only sign URLs for their own prefix.</li>
 *     <li>Size and content-type limits are enforced before signing (and the size is part of the signature).</li>
 * </ul>
 */
@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);
    private static final Pattern FOLDER = Pattern.compile("^[a-z][a-z0-9-]{1,30}$");

    /** Enough of a file to recognise its type. */
    private static final int SNIFF_BYTES = 64 * 1024;

    private final S3Client s3;
    private final S3Presigner presigner;
    private final DayoraProperties.Storage props;
    private final AppClock clock;

    public StorageService(S3Client s3, S3Presigner presigner, DayoraProperties props, AppClock clock) {
        this.s3 = s3;
        this.presigner = presigner;
        this.props = props.storage();
        this.clock = clock;
    }

    public record PresignedUpload(String key, String url, String method, Map<String, String> headers,
                                  Instant expiresAt) {
    }

    public PresignedUpload presignUpload(UUID userId, String folder, String fileName, String contentType,
                                         long sizeBytes) {
        return presignUpload(userId, folder, fileName, contentType, sizeBytes, props.allowedTypes(),
                props.maxFileBytes());
    }

    /**
     * Same as {@link #presignUpload(UUID, String, String, String, long)} with feature-specific limits, e.g. lecture
     * materials accept slides and documents up to 25 MB (E12-01).
     */
    public PresignedUpload presignUpload(UUID userId, String folder, String fileName, String contentType,
                                         long sizeBytes, Collection<String> allowedTypes, long maxBytes) {
        validate(folder, contentType, sizeBytes, allowedTypes, maxBytes);
        String key = userPrefix(userId) + folder + "/" + UUID.randomUUID() + "-" + sanitize(fileName);
        Duration ttl = Duration.ofMinutes(props.presignMinutes());
        var put = PutObjectRequest.builder().bucket(props.bucket()).key(key)
                .contentType(contentType).contentLength(sizeBytes).build();
        var signed = presigner.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(ttl).putObjectRequest(put).build());
        return new PresignedUpload(key, signed.url().toString(), "PUT", Map.of("Content-Type", contentType),
                clock.now().plus(ttl));
    }

    public String presignDownload(UUID userId, String key) {
        requireOwned(userId, key);
        var get = GetObjectRequest.builder().bucket(props.bucket()).key(key).build();
        return presigner.presignGetObject(GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(props.presignMinutes())).getObjectRequest(get).build())
                .url().toString();
    }

    /**
     * Reads a stored file on the server, e.g. a lecture PDF for text extraction (E12-02). Files over {@code maxBytes}
     * are refused before they are read into memory.
     */
    public byte[] read(UUID userId, String key, long maxBytes) {
        requireOwned(userId, key);
        var head = s3.headObject(HeadObjectRequest.builder().bucket(props.bucket()).key(key).build());
        if (head.contentLength() != null && head.contentLength() > maxBytes) {
            throw new BadRequestException("FILE_TOO_LARGE", "The file is too large to read");
        }
        return s3.getObjectAsBytes(GetObjectRequest.builder().bucket(props.bucket()).key(key).build()).asByteArray();
    }

    /**
     * Checks a file the browser says it has uploaded before it is attached to anything: it exists, came through the
     * upload URL of this feature, is not too large, and its content really is one of the allowed types. The type the
     * browser names is only a claim.
     *
     * @param contentType the type the file must have, or null when any of {@code allowedTypes} will do
     */
    public void requireUploaded(UUID userId, String folder, String key, String contentType,
                                Collection<String> allowedTypes, long maxBytes) {
        requireOwned(userId, key);
        if (!key.startsWith(userPrefix(userId) + folder + "/")) {
            throw new BadRequestException("INVALID_KEY", "Upload the file here first, then add it");
        }
        byte[] start;
        try {
            var head = s3.headObject(HeadObjectRequest.builder().bucket(props.bucket()).key(key).build());
            if (head.contentLength() != null && head.contentLength() > maxBytes) {
                throw new BadRequestException("FILE_TOO_LARGE",
                        "The file can be at most " + (maxBytes / (1024 * 1024)) + " MB");
            }
            start = s3.getObjectAsBytes(GetObjectRequest.builder().bucket(props.bucket()).key(key)
                    .range("bytes=0-" + (SNIFF_BYTES - 1)).build()).asByteArray();
        } catch (S3Exception e) {
            if (e.statusCode() == 404 || e.statusCode() == 416) { // missing, or empty
                throw new BadRequestException("FILE_MISSING", "The upload did not finish. Please try again.");
            }
            throw e;
        }
        boolean ok = contentType != null ? FileTypes.matches(start, contentType)
                : allowedTypes.stream().anyMatch(t -> FileTypes.matches(start, t));
        if (!ok) {
            throw new BadRequestException("FILE_TYPE_NOT_ALLOWED",
                    "The content of this file does not match its type. Save it again in the right format.");
        }
    }

    /** {@link #requireUploaded(UUID, String, String, String, Collection, long)} for a picture. */
    public void requireUploadedImage(UUID userId, String folder, String key) {
        requireUploaded(userId, folder, key, null,
                props.allowedTypes().stream().filter(t -> t.startsWith("image/")).toList(), props.maxFileBytes());
    }

    /** Stores a file the server made itself (the demo lecture PDF, E00-11 + E12). Returns its key. */
    public String store(UUID userId, String folder, String fileName, String contentType, byte[] bytes) {
        validate(folder, contentType, bytes.length, java.util.List.of(contentType), Math.max(1, bytes.length));
        String key = userPrefix(userId) + folder + "/" + UUID.randomUUID() + "-" + sanitize(fileName);
        s3.putObject(PutObjectRequest.builder().bucket(props.bucket()).key(key).contentType(contentType)
                .contentLength((long) bytes.length).build(), RequestBody.fromBytes(bytes));
        return key;
    }

    public void delete(UUID userId, String key) {
        requireOwned(userId, key);
        remove(key);
    }

    /** Deletes one file. Throws when storage can't be reached. */
    void remove(String key) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(props.bucket()).key(key).build());
    }

    /** Deletes every file of a user (E29-03). Throws when storage can't be reached, so the caller can try again. */
    public int deleteAll(UUID userId) {
        int count = 0;
        for (var page : s3.listObjectsV2Paginator(r -> r.bucket(props.bucket()).prefix(userPrefix(userId)))) {
            for (var object : page.contents()) {
                s3.deleteObject(DeleteObjectRequest.builder().bucket(props.bucket()).key(object.key()).build());
                count++;
            }
        }
        return count;
    }

    public boolean ownsKey(UUID userId, String key) {
        return key != null && key.startsWith(userPrefix(userId)) && !key.contains("..");
    }

    public void requireOwned(UUID userId, String key) {
        if (!ownsKey(userId, key)) {
            throw new NotFoundException("File");
        }
    }

    void validate(String folder, String contentType, long sizeBytes) {
        validate(folder, contentType, sizeBytes, props.allowedTypes(), props.maxFileBytes());
    }

    void validate(String folder, String contentType, long sizeBytes, Collection<String> allowedTypes,
                  long maxBytes) {
        if (folder == null || !FOLDER.matcher(folder).matches()) {
            throw new BadRequestException("INVALID_FOLDER", "Invalid upload folder");
        }
        if (contentType == null || !allowedTypes.contains(contentType)) {
            throw new BadRequestException("FILE_TYPE_NOT_ALLOWED",
                    "File type not allowed. Allowed: " + String.join(", ", allowedTypes));
        }
        if (sizeBytes <= 0 || sizeBytes > maxBytes) {
            throw new BadRequestException("FILE_TOO_LARGE",
                    "File must be between 1 byte and " + (maxBytes / (1024 * 1024)) + " MB");
        }
    }

    static String userPrefix(UUID userId) {
        return "users/" + userId + "/";
    }

    static String sanitize(String fileName) {
        String name = fileName == null ? "file" : fileName.replaceAll("[^A-Za-z0-9._-]", "_");
        if (name.length() > 80) {
            name = name.substring(name.length() - 80);
        }
        return name.isBlank() ? "file" : name;
    }

    /** Creates the bucket in dev (MinIO) if it does not exist yet. Never blocks startup. */
    @EventListener(ApplicationReadyEvent.class)
    public void ensureBucket() {
        if (!props.createBucket()) {
            return;
        }
        try {
            s3.headBucket(HeadBucketRequest.builder().bucket(props.bucket()).build());
        } catch (NoSuchBucketException e) {
            try {
                s3.createBucket(CreateBucketRequest.builder().bucket(props.bucket()).build());
                log.info("Created storage bucket {}", props.bucket());
            } catch (RuntimeException ex) {
                log.warn("Could not create bucket {}: {}", props.bucket(), ex.getMessage());
            }
        } catch (RuntimeException e) {
            log.warn("Object storage not reachable ({}). File features will fail until it is available.",
                    e.getMessage());
        }
    }
}
