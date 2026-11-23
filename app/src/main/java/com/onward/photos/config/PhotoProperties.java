package com.onward.photos.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Upload and gallery rules, bound from {@code app.photos.*}.
 */
@ConfigurationProperties(prefix = "app.photos")
public record PhotoProperties(List<String> allowedContentTypes, int maxListSize) {
}
