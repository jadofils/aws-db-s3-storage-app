package com.onward.photos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How photo links are made, bound from {@code app.links.*}.
 *
 * @param secretArn  Secrets Manager secret holding the CloudFront signing private key (PEM, PKCS#8).
 *                   Empty means links are not signed (running locally or in tests).
 * @param keyPairId  ID of the matching CloudFront public key, sent as {@code Key-Pair-Id}
 * @param ttlSeconds how long a photo link works after the gallery hands it out
 */
@ConfigurationProperties(prefix = "app.links")
public record PhotoLinkProperties(String secretArn, String keyPairId, long ttlSeconds) {
}
