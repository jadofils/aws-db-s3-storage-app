package com.onward.photos.links;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * CloudFront signed URLs for photos (custom policy).
 *
 * <p>CloudFront checks the signature at the edge before serving a photo, from its cache or from
 * the application. A link therefore works only until it expires: copying it out of the gallery
 * does not give lasting access. The signature is not part of CloudFront's cache key, so every
 * viewer still shares one cached copy of each photo.
 *
 * <p>The policy's resource is {@code https://*}{@code /api/photos/<id>/image}: the application does
 * not need to know the distribution's domain name, and a link opens only that one photo.
 *
 * <p>Expiry times are rounded up to the next {@link #ROUNDING}, so the gallery hands out the same
 * link for a few minutes and browsers can reuse their cached copy.
 */
public class CloudFrontSignedPhotoLinks implements PhotoLinks {

    static final Duration ROUNDING = Duration.ofMinutes(5);

    private final PrivateKey privateKey;
    private final String keyPairId;
    private final Duration ttl;
    private final Clock clock;

    public CloudFrontSignedPhotoLinks(PrivateKey privateKey, String keyPairId, Duration ttl, Clock clock) {
        this.privateKey = privateKey;
        this.keyPairId = keyPairId;
        this.ttl = ttl;
        this.clock = clock;
    }

    /** Reads a PEM "PRIVATE KEY" (PKCS#8, RSA), as stored in Secrets Manager by the infrastructure. */
    public static PrivateKey parsePrivateKey(String pem) {
        String base64 = pem.replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
        try {
            return KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("The photo link signing key is not a valid RSA private key.", ex);
        }
    }

    @Override
    public String imageUrl(UUID photoId) {
        String path = PhotoLinks.imagePath(photoId);
        long expires = roundUp(clock.instant().getEpochSecond() + ttl.toSeconds(), ROUNDING.toSeconds());
        String policy = "{\"Statement\":[{\"Resource\":\"https://*" + path
                + "\",\"Condition\":{\"DateLessThan\":{\"AWS:EpochTime\":" + expires + "}}}]}";
        byte[] policyBytes = policy.getBytes(StandardCharsets.UTF_8);
        return path
                + "?Policy=" + cloudFrontBase64(policyBytes)
                + "&Signature=" + cloudFrontBase64(sign(policyBytes))
                + "&Key-Pair-Id=" + keyPairId;
    }

    private byte[] sign(byte[] data) {
        try {
            Signature signer = Signature.getInstance("SHA1withRSA");   // the algorithm CloudFront requires
            signer.initSign(privateKey);
            signer.update(data);
            return signer.sign();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not sign the photo link.", ex);
        }
    }

    /** Base64 with the three characters CloudFront substitutes so the value is safe in a URL. */
    static String cloudFrontBase64(byte[] data) {
        return Base64.getEncoder().encodeToString(data)
                .replace('+', '-').replace('=', '_').replace('/', '~');
    }

    private static long roundUp(long value, long step) {
        return ((value + step - 1) / step) * step;
    }
}
