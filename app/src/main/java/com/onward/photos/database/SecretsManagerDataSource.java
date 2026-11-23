package com.onward.photos.database;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Properties;
import java.util.function.Supplier;
import java.util.logging.Logger;
import javax.sql.DataSource;

/**
 * Opens database connections with the username and password currently stored in Secrets Manager.
 *
 * <p>RDS rotates the managed password on a schedule. Reading it once at start-up would break new
 * connections after a rotation, so this class keeps the credentials for a short time only and,
 * if the database rejects the password, reads the secret again and retries once.
 *
 * <p>The connection pool (HikariCP, see {@code DatabaseConfig}) calls {@link #getConnection()}
 * whenever it needs a new connection.
 */
public class SecretsManagerDataSource implements DataSource {

    /** PostgreSQL error code for "password authentication failed". */
    static final String INVALID_PASSWORD = "28P01";

    private final String jdbcUrl;
    private final Supplier<DatabaseCredentials> secretReader;
    private final Duration cacheFor;
    private final Clock clock;

    private DatabaseCredentials cached;
    private Instant cachedAt = Instant.MIN;
    private PrintWriter logWriter;
    private int loginTimeoutSeconds;

    public SecretsManagerDataSource(String jdbcUrl, Supplier<DatabaseCredentials> secretReader,
                                    Duration cacheFor, Clock clock) {
        this.jdbcUrl = jdbcUrl;
        this.secretReader = secretReader;
        this.cacheFor = cacheFor;
        this.clock = clock;
    }

    @Override
    public Connection getConnection() throws SQLException {
        try {
            return connect(credentials(false));
        } catch (SQLException ex) {
            if (!INVALID_PASSWORD.equals(ex.getSQLState())) {
                throw ex;
            }
            // The password was probably rotated: read the secret again and retry once.
            return connect(credentials(true));
        }
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return connect(new DatabaseCredentials(username, password));
    }

    synchronized DatabaseCredentials credentials(boolean forceRefresh) {
        Instant now = clock.instant();
        if (forceRefresh || cached == null || now.isAfter(cachedAt.plus(cacheFor))) {
            cached = secretReader.get();
            cachedAt = now;
        }
        return cached;
    }

    protected Connection connect(DatabaseCredentials credentials) throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", credentials.username());
        props.setProperty("password", credentials.password());
        return DriverManager.getConnection(jdbcUrl, props);
    }

    @Override
    public PrintWriter getLogWriter() {
        return logWriter;
    }

    @Override
    public void setLogWriter(PrintWriter out) {
        this.logWriter = out;
    }

    @Override
    public void setLoginTimeout(int seconds) {
        this.loginTimeoutSeconds = seconds;
    }

    @Override
    public int getLoginTimeout() {
        return loginTimeoutSeconds;
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException();
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        if (iface.isInstance(this)) {
            return iface.cast(this);
        }
        throw new SQLException("Not a wrapper for " + iface);
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) {
        return iface.isInstance(this);
    }
}
