package com.onward.photos.links;

import java.util.UUID;

/**
 * Makes the link the browser uses to show a photo. In AWS the link is a short-lived CloudFront
 * signed URL, so a copied link stops working; locally it is the plain image path.
 */
public interface PhotoLinks {

    String imageUrl(UUID photoId);

    /** The path the application serves a photo's bytes from (before any signature is added). */
    static String imagePath(UUID photoId) {
        return "/api/photos/" + photoId + "/image";
    }
}
