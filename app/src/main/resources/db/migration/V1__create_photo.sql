-- One row per delivery photo. The photo FILE is in S3; this row holds its details and the link
-- to the file: object_key (where it is in the bucket) and object_version (which S3 version).
CREATE TABLE photo (
    id                 UUID          PRIMARY KEY,
    title              VARCHAR(120)  NOT NULL,
    description        VARCHAR(1000),
    delivery_reference VARCHAR(40)   NOT NULL,
    city               VARCHAR(80),
    uploaded_by        VARCHAR(80),
    object_key         VARCHAR(255)  NOT NULL UNIQUE,
    object_version     VARCHAR(255),
    content_type       VARCHAR(50)   NOT NULL,
    size_bytes         BIGINT        NOT NULL,
    uploaded_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    -- Set when the photo is deleted; the row is kept so the photo can be restored.
    deleted_at         TIMESTAMP WITH TIME ZONE
);

CREATE INDEX photo_uploaded_at_idx ON photo (uploaded_at);
CREATE INDEX photo_delivery_reference_idx ON photo (delivery_reference);
