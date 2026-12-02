package com.onward.photos.dto;

import com.onward.photos.links.PhotoLinks;
import com.onward.photos.model.Photo;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A photo as the browser sees it. The storage key and version stay on the server: the only way
 * to see the photo is {@code imageUrl}, which is served by this application. In AWS it is a
 * short-lived CloudFront signed link; it is null for a deleted photo.
 */
public record PhotoResponse(
        UUID id,
        String title,
        String description,
        String deliveryReference,
        String city,
        String uploadedBy,
        String contentType,
        long sizeBytes,
        OffsetDateTime uploadedAt,
        OffsetDateTime deletedAt,
        String imageUrl) {

    public static PhotoResponse from(Photo p, PhotoLinks links) {
        return new PhotoResponse(p.id(), p.title(), p.description(), p.deliveryReference(), p.city(),
                p.uploadedBy(), p.contentType(), p.sizeBytes(), p.uploadedAt(), p.deletedAt(),
                p.deleted() ? null : links.imageUrl(p.id()));
    }
}
