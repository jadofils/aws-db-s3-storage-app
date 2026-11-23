package com.onward.photos.dto;

/**
 * The text fields sent with an uploaded photo (multipart form fields).
 */
public record PhotoUpload(
        String title,
        String description,
        String deliveryReference,
        String city,
        String uploadedBy) {
}
