package com.onward.photos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * What the About page shows, bound from {@code app.info.*}.
 */
@ConfigurationProperties(prefix = "app.info")
public record AppInfoProperties(String studentName, String labName, String applicationName) {
}
