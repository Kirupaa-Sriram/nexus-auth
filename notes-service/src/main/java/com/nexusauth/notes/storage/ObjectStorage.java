package com.nexusauth.notes.storage;

import java.io.InputStream;

/** Port: the service layer depends on this, not on the AWS SDK. Swap S3 for GCS/MinIO/in-memory without touching it. */
public interface ObjectStorage {
    void put(String key, byte[] data, String contentType);
    /** Caller must close the stream. */
    InputStream open(String key);
    void delete(String key);
}
