package com.onward.photos.storage;

import com.onward.photos.exception.NotFoundException;
import java.io.InputStream;
import java.util.Map;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/**
 * Photo files in the private S3 bucket. Requests go through the VPC's S3 gateway endpoint; the
 * bucket policy refuses photo downloads from anywhere else.
 *
 * <p>The bucket is versioned:
 * <ul>
 *   <li>delete adds a "delete marker" - the photo stops being served but its version remains;</li>
 *   <li>restore copies the remembered version back on top, so it is current again. This needs
 *       only read and write permission; the app can never permanently delete a version.</li>
 * </ul>
 *
 * <p>Each file carries user metadata (photo ID, delivery reference, title, upload time). S3 copies
 * it with the file on restore and to the replica bucket, so the Frankfurt copy identifies itself
 * even if the database in Ireland is lost.
 */
public class S3PhotoStorage implements PhotoStorage {

    private final S3Client s3;
    private final String bucket;

    public S3PhotoStorage(S3Client s3, String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public String put(String key, String contentType, Map<String, String> metadata, InputStream content, long size) {
        return s3.putObject(
                r -> r.bucket(bucket).key(key).contentType(contentType).metadata(metadata),
                RequestBody.fromInputStream(content, size)
        ).versionId();
    }

    @Override
    public InputStream open(String key) {
        try {
            return s3.getObject(r -> r.bucket(bucket).key(key));
        } catch (NoSuchKeyException ex) {
            throw new NotFoundException("Photo file not found.");
        }
    }

    @Override
    public void delete(String key) {
        s3.deleteObject(r -> r.bucket(bucket).key(key));
    }

    @Override
    public String restore(String key, String versionId) {
        return s3.copyObject(r -> r
                .sourceBucket(bucket).sourceKey(key).sourceVersionId(versionId)
                .destinationBucket(bucket).destinationKey(key)
        ).versionId();
    }
}
