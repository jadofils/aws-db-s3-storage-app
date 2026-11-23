package com.onward.photos.repository;

import com.onward.photos.model.Photo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Reads and writes photo details with plain SQL. The same SQL runs on PostgreSQL (RDS) and on
 * the in-memory H2 database used locally and in tests.
 */
@Repository
public class PhotoRepository {

    private static final String COLUMNS = """
            id, title, description, delivery_reference, city, uploaded_by,
            object_key, object_version, content_type, size_bytes, uploaded_at, deleted_at""";

    private final JdbcClient jdbc;

    public PhotoRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Photo p) {
        jdbc.sql("INSERT INTO photo (" + COLUMNS + ") VALUES "
                        + "(:id, :title, :description, :deliveryReference, :city, :uploadedBy, "
                        + ":objectKey, :objectVersion, :contentType, :sizeBytes, :uploadedAt, :deletedAt)")
                .param("id", p.id())
                .param("title", p.title())
                .param("description", p.description())
                .param("deliveryReference", p.deliveryReference())
                .param("city", p.city())
                .param("uploadedBy", p.uploadedBy())
                .param("objectKey", p.objectKey())
                .param("objectVersion", p.objectVersion())
                .param("contentType", p.contentType())
                .param("sizeBytes", p.sizeBytes())
                .param("uploadedAt", p.uploadedAt())
                .param("deletedAt", p.deletedAt())
                .update();
    }

    public Optional<Photo> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM photo WHERE id = :id")
                .param("id", id)
                .query(PhotoRepository::map)
                .optional();
    }

    /** The gallery: photos not deleted, newest first. */
    public List<Photo> findActive(int limit) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM photo WHERE deleted_at IS NULL "
                        + "ORDER BY uploaded_at DESC LIMIT :limit")
                .param("limit", limit)
                .query(PhotoRepository::map)
                .list();
    }

    /** Recently deleted photos, which can still be restored. */
    public List<Photo> findDeleted(int limit) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM photo WHERE deleted_at IS NOT NULL "
                        + "ORDER BY deleted_at DESC LIMIT :limit")
                .param("limit", limit)
                .query(PhotoRepository::map)
                .list();
    }

    public void markDeleted(UUID id, OffsetDateTime at) {
        jdbc.sql("UPDATE photo SET deleted_at = :at WHERE id = :id")
                .param("at", at)
                .param("id", id)
                .update();
    }

    public void markRestored(UUID id, String objectVersion) {
        jdbc.sql("UPDATE photo SET deleted_at = NULL, object_version = :version WHERE id = :id")
                .param("version", objectVersion)
                .param("id", id)
                .update();
    }

    private static Photo map(ResultSet rs, int row) throws SQLException {
        return new Photo(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                rs.getString("description"),
                rs.getString("delivery_reference"),
                rs.getString("city"),
                rs.getString("uploaded_by"),
                rs.getString("object_key"),
                rs.getString("object_version"),
                rs.getString("content_type"),
                rs.getLong("size_bytes"),
                rs.getObject("uploaded_at", OffsetDateTime.class),
                rs.getObject("deleted_at", OffsetDateTime.class));
    }
}
