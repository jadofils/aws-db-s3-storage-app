package com.onward.photos.storage;

import com.onward.photos.config.StorageProperties;
import java.nio.file.Path;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

/**
 * Chooses where photo files go, from {@code app.storage.mode}: {@code s3} in AWS, {@code local}
 * everywhere else.
 */
@Configuration
public class StorageConfig {

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "app.storage.mode", havingValue = "s3")
    public S3Client s3Client() {
        return S3Client.create();   // Region from AWS_REGION, credentials from the ECS task role
    }

    @Bean
    @ConditionalOnProperty(name = "app.storage.mode", havingValue = "s3")
    public PhotoStorage s3PhotoStorage(S3Client s3, StorageProperties props) {
        if (props.bucket() == null || props.bucket().isBlank()) {
            throw new IllegalStateException("app.storage.bucket (PHOTOS_BUCKET) must be set in s3 mode.");
        }
        return new S3PhotoStorage(s3, props.bucket());
    }

    @Bean
    @ConditionalOnProperty(name = "app.storage.mode", havingValue = "local", matchIfMissing = true)
    public PhotoStorage localPhotoStorage(StorageProperties props) {
        return new LocalPhotoStorage(Path.of(props.localDirectory()));
    }
}
