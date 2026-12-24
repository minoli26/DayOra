package com.dayora.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/** Object storage in memory behind a mocked {@link S3Client}: only what the app uses. */
public final class FakeS3 {

    /** The first bytes of a PNG picture. */
    public static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};

    private final Map<String, byte[]> files = new ConcurrentHashMap<>();
    private volatile boolean down;

    public FakeS3(S3Client s3) {
        when(s3.headObject(any(HeadObjectRequest.class))).thenAnswer(i -> HeadObjectResponse.builder()
                .contentLength((long) get(i.<HeadObjectRequest>getArgument(0).key()).length).build());
        when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenAnswer(i -> {
            GetObjectRequest r = i.getArgument(0);
            byte[] b = get(r.key());
            int max = r.range() == null ? b.length : Integer.parseInt(r.range().split("-")[1]) + 1;
            return ResponseBytes.fromByteArray(GetObjectResponse.builder().build(),
                    Arrays.copyOf(b, Math.min(b.length, max)));
        });
        when(s3.deleteObject(any(DeleteObjectRequest.class))).thenAnswer(i -> {
            available();
            files.remove(i.<DeleteObjectRequest>getArgument(0).key());
            return DeleteObjectResponse.builder().build();
        });
    }

    public void put(String key, byte[] bytes) {
        files.put(key, bytes);
    }

    public boolean has(String key) {
        return files.containsKey(key);
    }

    public void down(boolean value) {
        down = value;
    }

    private byte[] get(String key) {
        available();
        byte[] b = files.get(key);
        if (b == null) {
            throw NoSuchKeyException.builder().statusCode(404).message("missing").build();
        }
        return b;
    }

    private void available() {
        if (down) {
            throw SdkClientException.create("storage is down");
        }
    }
}
