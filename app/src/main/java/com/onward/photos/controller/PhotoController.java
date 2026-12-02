package com.onward.photos.controller;

import com.onward.photos.config.StorageProperties;
import com.onward.photos.dto.PhotoResponse;
import com.onward.photos.dto.PhotoUpload;
import com.onward.photos.links.PhotoLinks;
import com.onward.photos.model.Photo;
import com.onward.photos.service.PhotoService;
import com.onward.photos.service.PhotoService.PhotoImage;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * The photo API used by the browser UI.
 *
 * <pre>
 * GET    /api/photos               gallery (not deleted), newest first
 * GET    /api/photos/deleted       recently deleted, can be restored
 * POST   /api/photos               upload: multipart file + title, description, deliveryReference, city, uploadedBy
 * GET    /api/photos/{id}/image    the photo itself, streamed from storage (cached by CloudFront;
 *                                  in AWS reachable only with a signed link from the gallery)
 * DELETE /api/photos/{id}          delete (recoverable)
 * POST   /api/photos/{id}/restore  restore a deleted photo
 * </pre>
 */
@RestController
@RequestMapping("/api/photos")
public class PhotoController {

    private final PhotoService photos;
    private final StorageProperties storage;
    private final PhotoLinks links;

    public PhotoController(PhotoService photos, StorageProperties storage, PhotoLinks links) {
        this.photos = photos;
        this.storage = storage;
        this.links = links;
    }

    @GetMapping
    public List<PhotoResponse> gallery() {
        return photos.gallery().stream().map(this::response).toList();
    }

    @GetMapping("/deleted")
    public List<PhotoResponse> recentlyDeleted() {
        return photos.recentlyDeleted().stream().map(this::response).toList();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PhotoResponse upload(@RequestPart("file") MultipartFile file,
                                @RequestParam("title") String title,
                                @RequestParam(value = "description", required = false) String description,
                                @RequestParam(value = "deliveryReference", required = false) String deliveryReference,
                                @RequestParam(value = "city", required = false) String city,
                                @RequestParam(value = "uploadedBy", required = false) String uploadedBy) {
        PhotoUpload form = new PhotoUpload(title, description, deliveryReference, city, uploadedBy);
        return response(photos.upload(form, file));
    }

    /**
     * Streams the photo from storage. The browser never learns where it is stored. The response
     * may be cached by CloudFront at the edge, so repeat views do not reach this application.
     * Cross-Origin-Resource-Policy stops other websites from embedding the photo.
     */
    @GetMapping("/{id}/image")
    public ResponseEntity<InputStreamResource> image(@PathVariable UUID id) {
        PhotoImage image = photos.image(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.photo().contentType()))
                .contentLength(image.photo().sizeBytes())
                .cacheControl(CacheControl.maxAge(Duration.ofSeconds(storage.imageCacheSeconds())).cachePublic())
                .header("Content-Disposition", ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", "same-origin")
                .body(new InputStreamResource(image.content()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        photos.delete(id);
    }

    @PostMapping("/{id}/restore")
    public PhotoResponse restore(@PathVariable UUID id) {
        return response(photos.restore(id));
    }

    private PhotoResponse response(Photo photo) {
        return PhotoResponse.from(photo, links);
    }
}
