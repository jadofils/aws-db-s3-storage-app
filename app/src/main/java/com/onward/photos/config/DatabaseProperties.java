package com.onward.photos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The RDS database in AWS, bound from {@code app.db.*}. Only names and addresses: the username
 * and password are read from Secrets Manager at runtime, never configured.
 */
@ConfigurationProperties(prefix = "app.db")
public record DatabaseProperties(String secretArn, String host, int port, String name) {

    /** TLS is required (sslmode=require); RDS for PostgreSQL also refuses unencrypted connections. */
    public String jdbcUrl() {
        return "jdbc:postgresql://" + host + ":" + port + "/" + name + "?sslmode=require";
    }
}
