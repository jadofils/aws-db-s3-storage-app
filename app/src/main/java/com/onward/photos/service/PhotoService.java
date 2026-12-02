package com.onward.photos.service;

import com.onward.photos.config.PhotoProperties;
import com.onward.photos.dto.PhotoUpload;
import com.onward.photos.exception.BadRequestException;
import com.onward.photos.exception.NotFoundException;
import com.onward.photos.model.Photo;
import com.onward.photos.repository.PhotoRepository;
import com.onward.photos.storage.PhotoStorage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Upload, list, view, delete and restore delivery photos.
 *
 * <p>Each photo lives in two places, kept in step here: the file in storage (S3) and its
 * details in the database. The database row holds the file's key, which links the two.
 */
@Service
public class PhotoService {

    private static final Logger log = LoggerFactory.getLogger(PhotoService.class);
    private static final Pattern DELIVERY_REFERENCE = Pattern.compile("^[A-Za-z0-9-]{3,40}$");
    private static final DateTimeFormatter KEY_MONTH = DateTimeFormatter.ofPattern("yyyy/MM");
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg", "image/png", "png", "image/webp", "webp");

    private final PhotoRepository repository;
    private final PhotoStorage storage;
    private final PhotoProperties props;

    public PhotoService(PhotoRepository repository, PhotoStorage storage, PhotoProperties props) {
        this.repository = repository;
        this.storage = storage;
        this.props = props;
    }

    /** Stores the file first, then its details. If the details fail, the file is removed again. */
    public Photo upload(PhotoUpload form, MultipartFile file) {
        String contentType = validate(form, file);
        UUID id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        // e.g. photos/2026/11/3f1c...-....jpg - the key is generated, never taken from the user.
        String key = "photos/" + now.format(KEY_MONTH) + "/" + id + "." + EXTENSIONS.get(contentType);

        String title = clean(form.title());
        String deliveryReference = clean(form.deliveryReference()).toUpperCase();
        // Travels with the file to the replica, so the photo can be identified without the database.
        // S3 metadata must be ASCII, so the free-text title is URL-encoded.
        Map<String, String> metadata = Map.of(
                "photo-id", id.toString(),
                "delivery-reference", deliveryReference,
                "uploaded-at", now.toString(),
                "title", URLEncoder.encode(title, StandardCharsets.UTF_8));

        String version;
        try (InputStream in = file.getInputStream()) {
            version = storage.put(key, contentType, metadata, in, file.getSize());
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read the uploaded photo.", ex);
        }

        Photo photo = new Photo(id, title, clean(form.description()),
                deliveryReference, clean(form.city()), clean(form.uploadedBy()),
                key, version, contentType, file.getSize(), now, null);
        try {
            repository.insert(photo);
        } catch (RuntimeException ex) {
            log.warn("Saving details failed; removing the stored file {}", key);
            storage.delete(key);
            throw ex;
        }
        log.info("Uploaded photo {} for delivery {}", id, photo.deliveryReference());
        return photo;
    }

    public List<Photo> gallery() {
        return repository.findActive(props.maxListSize());
    }

    public List<Photo> recentlyDeleted() {
        return repository.findDeleted(props.maxListSize());
    }

    /** A photo that is not deleted, and a stream of its bytes from storage. */
    public PhotoImage image(UUID id) {
        Photo photo = active(id);
        return new PhotoImage(photo, storage.open(photo.objectKey()));
    }

    /** Hides the photo: the file gets a delete marker and the row is marked deleted. Both can be undone. */
    public void delete(UUID id) {
        Photo photo = active(id);
        storage.delete(photo.objectKey());
        repository.markDeleted(id, OffsetDateTime.now(ZoneOffset.UTC));
        log.info("Deleted photo {}", id);
    }

    /** Brings a deleted photo back: its remembered file version becomes current again. */
    public Photo restore(UUID id) {
        Photo photo = repository.findById(id).orElseThrow(() -> new NotFoundException("Photo not found."));
        if (!photo.deleted()) {
            return photo;
        }
        String version = storage.restore(photo.objectKey(), photo.objectVersion());
        repository.markRestored(id, version != null ? version : photo.objectVersion());
        log.info("Restored photo {}", id);
        return repository.findById(id).orElseThrow();
    }

    private Photo active(UUID id) {
        return repository.findById(id)
                .filter(p -> !p.deleted())
                .orElseThrow(() -> new NotFoundException("Photo not found."));
    }

    private String validate(PhotoUpload form, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a photo to upload.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !props.allowedContentTypes().contains(contentType)
                || !EXTENSIONS.containsKey(contentType)) {
            throw new BadRequestException("Only JPEG, PNG and WebP photos are accepted.");
        }
        require(form.title(), "Title", 120);
        optional(form.description(), "Description", 1000);
        optional(form.city(), "City", 80);
        optional(form.uploadedBy(), "Uploaded by", 80);
        if (form.deliveryReference() == null || !DELIVERY_REFERENCE.matcher(form.deliveryReference().trim()).matches()) {
            throw new BadRequestException("Delivery reference must be 3-40 letters, digits or dashes.");
        }
        return contentType;
    }

    private static void require(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " is required.");
        }
        optional(value, field, max);
    }

    private static void optional(String value, String field, int max) {
        if (value != null && value.trim().length() > max) {
            throw new BadRequestException(field + " must be at most " + max + " characters.");
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public record PhotoImage(Photo photo, InputStream content) {
    }
}
