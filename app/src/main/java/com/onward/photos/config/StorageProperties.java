package com.onward.photos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where photo files are kept, bound from {@code app.storage.*}.
 *
 * @param mode              {@code s3} in AWS, {@code local} on a laptop or in tests
 * @param bucket            the S3 photo bucket (s3 mode)
 * @param localDirectory    folder for photo files (local mode)
 * @param imageCacheSeconds how long CloudFront and browsers may cache a photo
 */
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(String mode, String bucket, String localDirectory, long imageCacheSeconds) {
}
