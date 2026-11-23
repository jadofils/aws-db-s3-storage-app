package com.onward.photos.database;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.databind.json.JsonMapper;

/**
 * Username and password from the RDS-managed secret. The secret's value is JSON:
 * {@code {"username":"...","password":"..."}}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DatabaseCredentials(String username, String password) {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public static DatabaseCredentials fromSecretJson(String secretJson) {
        DatabaseCredentials credentials = JSON.readValue(secretJson, DatabaseCredentials.class);
        if (credentials.username() == null || credentials.password() == null) {
            throw new IllegalStateException("Database secret must contain username and password.");
        }
        return credentials;
    }

    /** Never print the password, even by accident in a log line. */
    @Override
    public String toString() {
        return "DatabaseCredentials[username=" + username + ", password=****]";
    }
}
