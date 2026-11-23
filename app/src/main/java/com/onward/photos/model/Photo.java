package com.onward.photos.model;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One row of the {@code photo} table: a delivery photo's details plus the link to its file
 * in storage ({@code objectKey} and {@code objectVersion}).
 */
public record Photo(
        UUID id,
        String title,
        String description,
        String deliveryReference,
        String city,
        String uploadedBy,
        String objectKey,
        String objectVersion,
        String contentType,
        long sizeBytes,
        OffsetDateTime uploadedAt,
        OffsetDateTime deletedAt) {

    public boolean deleted() {
        return deletedAt != null;
    }
}
