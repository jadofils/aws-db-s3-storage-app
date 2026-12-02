package com.onward.photos.links;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Checks that photo links are valid CloudFront signed URLs: a custom policy limited to one photo
 * and an expiry, signed with SHA1withRSA, in CloudFront's URL-safe base64.
 */
class CloudFrontSignedPhotoLinksTest {

    private static final UUID PHOTO = UUID.fromString("3f1c0d6e-0000-4000-8000-000000000001");
    private static final Instant NOW = Instant.parse("2026-12-02T10:01:30Z");

    private static KeyPair keys;

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
    }

    private static CloudFrontSignedPhotoLinks links(Instant now) {
        return new CloudFrontSignedPhotoLinks(keys.getPrivate(), "K2EXAMPLE", Duration.ofHours(1),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void linkIsASignedUrlForThatPhotoOnly() throws Exception {
        String url = links(NOW).imageUrl(PHOTO);

        assertThat(url).startsWith("/api/photos/" + PHOTO + "/image?Policy=");
        Map<String, String> query = query(url);
        assertThat(query).containsOnlyKeys("Policy", "Signature", "Key-Pair-Id");
        assertThat(query.get("Key-Pair-Id")).isEqualTo("K2EXAMPLE");
        // CloudFront's URL-safe alphabet: no '+', '=' or '/' in the values.
        assertThat(query.get("Policy") + query.get("Signature")).doesNotContain("+", "=", "/");

        String policy = new String(decode(query.get("Policy")), StandardCharsets.UTF_8);
        // 10:01:30 + 1 hour = 11:01:30, rounded up to 11:05:00.
        long expires = Instant.parse("2026-12-02T11:05:00Z").getEpochSecond();
        assertThat(policy).isEqualTo("{\"Statement\":[{\"Resource\":\"https://*/api/photos/" + PHOTO
                + "/image\",\"Condition\":{\"DateLessThan\":{\"AWS:EpochTime\":" + expires + "}}}]}");

        Signature verifier = Signature.getInstance("SHA1withRSA");
        verifier.initVerify(keys.getPublic());
        verifier.update(policy.getBytes(StandardCharsets.UTF_8));
        assertThat(verifier.verify(decode(query.get("Signature")))).isTrue();
    }

    @Test
    void sameLinkWithinTheRoundingWindowSoBrowsersCanCacheIt() {
        String first = links(NOW).imageUrl(PHOTO);
        String twoMinutesLater = links(NOW.plusSeconds(120)).imageUrl(PHOTO);
        String nextWindow = links(NOW.plus(CloudFrontSignedPhotoLinks.ROUNDING)).imageUrl(PHOTO);

        assertThat(twoMinutesLater).isEqualTo(first);
        assertThat(nextWindow).isNotEqualTo(first);
    }

    @Test
    void readsAPemPrivateKey() {
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                        .encodeToString(keys.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";

        assertThat(CloudFrontSignedPhotoLinks.parsePrivateKey(pem).getEncoded())
                .isEqualTo(keys.getPrivate().getEncoded());
        assertThatThrownBy(() -> CloudFrontSignedPhotoLinks.parsePrivateKey("not a key"))
                .isInstanceOf(IllegalStateException.class);
    }

    private static Map<String, String> query(String url) {
        Map<String, String> params = new LinkedHashMap<>();
        for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
            int eq = pair.indexOf('=');
            params.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return params;
    }

    private static byte[] decode(String cloudFrontBase64) {
        return Base64.getDecoder().decode(
                cloudFrontBase64.replace('-', '+').replace('_', '=').replace('~', '/'));
    }
}
