package com.onward.photos.links;

import com.onward.photos.config.PhotoLinkProperties;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;

/**
 * Chooses how photo links are made, from {@code app.links.secret-arn}:
 * signed CloudFront URLs in AWS, the plain image path everywhere else.
 */
@Configuration
public class PhotoLinkConfig {

    /**
     * In AWS: reads the signing key once at start-up with the ECS task role. A new key gets a new
     * CloudFront key ID, which changes the task definition, so ECS replaces the containers and they
     * read the new key.
     */
    @Bean
    @ConditionalOnExpression("!'${app.links.secret-arn:}'.isEmpty()")
    public PhotoLinks signedPhotoLinks(PhotoLinkProperties props) {
        if (props.keyPairId() == null || props.keyPairId().isBlank()) {
            throw new IllegalStateException("app.links.key-pair-id (PHOTO_LINK_KEY_PAIR_ID) must be set with the signing key.");
        }
        String pem;
        try (SecretsManagerClient secrets = SecretsManagerClient.create()) {
            pem = secrets.getSecretValue(r -> r.secretId(props.secretArn())).secretString();
        }
        return new CloudFrontSignedPhotoLinks(CloudFrontSignedPhotoLinks.parsePrivateKey(pem),
                props.keyPairId(), Duration.ofSeconds(props.ttlSeconds()), Clock.systemUTC());
    }

    @Bean
    @ConditionalOnExpression("'${app.links.secret-arn:}'.isEmpty()")
    public PhotoLinks plainPhotoLinks() {
        return PhotoLinks::imagePath;
    }
}
