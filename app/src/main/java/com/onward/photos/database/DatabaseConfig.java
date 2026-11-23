package com.onward.photos.database;

import com.onward.photos.config.DatabaseProperties;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Clock;
import java.time.Duration;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.secretsmanager.SecretsManagerClient;

/**
 * In AWS (DB_SECRET_ARN is set): connect to RDS for PostgreSQL with credentials read from
 * Secrets Manager. The SDK signs in with the ECS task role, so no key or password is in code,
 * in the image or in an environment variable.
 *
 * <p>Anywhere else this class is skipped and Spring Boot uses the in-memory H2 database from
 * application.properties.
 */
@Configuration
@ConditionalOnExpression("!'${app.db.secret-arn:}'.isEmpty()")
public class DatabaseConfig {

    @Bean(destroyMethod = "close")
    public SecretsManagerClient secretsManagerClient() {
        return SecretsManagerClient.create();   // Region from AWS_REGION, credentials from the task role
    }

    @Bean
    public DataSource dataSource(DatabaseProperties db, SecretsManagerClient secrets) {
        SecretsManagerDataSource source = new SecretsManagerDataSource(
                db.jdbcUrl(),
                () -> DatabaseCredentials.fromSecretJson(
                        secrets.getSecretValue(r -> r.secretId(db.secretArn())).secretString()),
                Duration.ofMinutes(10),
                Clock.systemUTC());

        // Connection pool: reuses connections and asks the source above for new ones when needed.
        HikariDataSource pool = new HikariDataSource();
        pool.setPoolName("photos-db");
        pool.setDataSource(source);
        pool.setMaximumPoolSize(10);
        pool.setMaxLifetime(Duration.ofMinutes(15).toMillis());   // recycle before a rotation matters
        return pool;
    }
}
