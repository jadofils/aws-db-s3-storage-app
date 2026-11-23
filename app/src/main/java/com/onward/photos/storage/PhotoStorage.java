package com.onward.photos.storage;

import java.io.InputStream;

/**
 * Where photo files are kept. In AWS this is the private S3 bucket; locally a folder.
 * Callers never get a link to the stored file, only its bytes, so a photo can be seen only
 * through this application.
 */
public interface PhotoStorage {

    /** Stores a new photo and returns its version ID (null where versions do not exist). */
    String put(String key, String contentType, InputStream content, long size);

    /** Opens the current version of a photo. */
    InputStream open(String key);

    /** Deletes a photo so it is no longer served. The previous version is kept and can be restored. */
    void delete(String key);

    /** Makes the given earlier version current again; returns the new version ID. */
    String restore(String key, String versionId);
}
