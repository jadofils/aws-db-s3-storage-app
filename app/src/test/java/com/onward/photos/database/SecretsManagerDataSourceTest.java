package com.onward.photos.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * The password-rotation behaviour, without a real database or Secrets Manager.
 */
class SecretsManagerDataSourceTest {

    @Test
    void readsUsernameAndPasswordFromRdsSecretJson() {
        DatabaseCredentials c = DatabaseCredentials.fromSecretJson(
                "{\"username\":\"photos_admin\",\"password\":\"p@ss\",\"engine\":\"postgres\"}");
        assertThat(c.username()).isEqualTo("photos_admin");
        assertThat(c.password()).isEqualTo("p@ss");
        assertThat(c.toString()).doesNotContain("p@ss");
    }

    @Test
    void rejectsSecretWithoutPassword() {
        assertThatThrownBy(() -> DatabaseCredentials.fromSecretJson("{\"username\":\"x\"}"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cachesTheSecretThenReadsItAgainAfterTheCacheTime() {
        AtomicInteger reads = new AtomicInteger();
        MutableClock clock = new MutableClock();
        SecretsManagerDataSource ds = new SecretsManagerDataSource("jdbc:none",
                () -> new DatabaseCredentials("u", "p" + reads.incrementAndGet()), Duration.ofMinutes(10), clock);

        assertThat(ds.credentials(false).password()).isEqualTo("p1");
        assertThat(ds.credentials(false).password()).isEqualTo("p1");
        clock.now = clock.now.plus(Duration.ofMinutes(11));
        assertThat(ds.credentials(false).password()).isEqualTo("p2");
    }

    @Test
    void afterRotationRereadsTheSecretAndRetriesOnce() throws SQLException {
        AtomicInteger reads = new AtomicInteger();
        List<String> triedPasswords = new ArrayList<>();
        SecretsManagerDataSource ds = new SecretsManagerDataSource("jdbc:none",
                () -> new DatabaseCredentials("u", reads.incrementAndGet() == 1 ? "old" : "new"),
                Duration.ofMinutes(10), Clock.systemUTC()) {
            @Override
            protected Connection connect(DatabaseCredentials credentials) throws SQLException {
                triedPasswords.add(credentials.password());
                if (credentials.password().equals("old")) {
                    throw new SQLException("password authentication failed", INVALID_PASSWORD);
                }
                return null;   // stands in for a real connection
            }
        };

        ds.getConnection();
        assertThat(triedPasswords).containsExactly("old", "new");
    }

    private static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
