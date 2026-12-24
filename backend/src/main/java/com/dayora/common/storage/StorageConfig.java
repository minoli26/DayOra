package com.dayora.common.storage;

import com.dayora.common.config.DayoraProperties;
import java.net.URI;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * S3 clients (E00-10). In dev the endpoint is MinIO; in production leave the endpoint empty to use AWS S3.
 * The presigner uses the <em>public</em> endpoint because browsers upload/download directly with the URL.
 */
@Configuration
public class StorageConfig {

    @Bean(destroyMethod = "close")
    S3Client s3Client(DayoraProperties props) {
        var s = props.storage();
        var builder = S3Client.builder()
                .region(Region.of(s.region()))
                .credentialsProvider(credentials(s))
                // storage that does not answer must not keep requests waiting
                .overrideConfiguration(o -> o.apiCallAttemptTimeout(Duration.ofSeconds(20))
                        .apiCallTimeout(Duration.ofSeconds(45)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(s.pathStyle()).build());
        if (s.endpoint() != null && !s.endpoint().isBlank()) {
            builder.endpointOverride(URI.create(s.endpoint()));
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    S3Presigner s3Presigner(DayoraProperties props) {
        var s = props.storage();
        var builder = S3Presigner.builder()
                .region(Region.of(s.region()))
                .credentialsProvider(credentials(s))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(s.pathStyle()).build());
        if (s.publicEndpoint() != null && !s.publicEndpoint().isBlank()) {
            builder.endpointOverride(URI.create(s.publicEndpoint()));
        }
        return builder.build();
    }

    /**
     * Access keys for MinIO / SeaweedFS in development. On AWS leave them empty: the ECS task role is used through the
     * default credentials chain, so no long-lived key is stored anywhere (E00).
     */
    private static AwsCredentialsProvider credentials(DayoraProperties.Storage s) {
        if (s.accessKey() == null || s.accessKey().isBlank()) {
            return DefaultCredentialsProvider.builder().build();
        }
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(s.accessKey(), s.secretKey()));
    }
}
