package backend.media;

import java.util.Optional;

/**
 * Byte-level object storage used to write (and probe) derived product image variants.
 * <p>
 * Production uses S3 PutObject/HeadObject. Tests use an in-memory map. Original
 * bytes are read with HTTP GET against the public base URL when the S3
 * implementation is active, because the bucket is already public.
 * </p>
 */
public interface MediaObjectStore {

    /**
     * Reads object bytes for {@code key}, or empty when the object is missing.
     *
     * @param key object key inside the bucket
     * @return bytes when present
     */
    Optional<byte[]> get(String key);

    /**
     * Writes or overwrites {@code key}. No-op stores ignore the call.
     *
     * @param key         object key
     * @param bytes       payload
     * @param contentType MIME type stored with the object
     */
    void put(String key, byte[] bytes, String contentType);

    /**
     * Returns whether {@code key} already exists. Used by backfill to stay idempotent.
     *
     * @param key object key
     * @return true when the object is present
     */
    boolean exists(String key);

    /**
     * Returns whether put/exists talk to a real store. False skips generation.
     *
     * @return true when variants can be written
     */
    boolean isWritable();
}
