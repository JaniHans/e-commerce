package backend.media;

import java.util.Optional;

/**
 * Store used when S3 write is not configured. Generation and backfill skip work.
 */
public final class NoOpMediaObjectStore implements MediaObjectStore {

    @Override
    public Optional<byte[]> get(String key) {
        return Optional.empty();
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        // Intentionally empty: local/CI start without a writable bucket.
    }

    @Override
    public boolean exists(String key) {
        return false;
    }

    @Override
    public boolean isWritable() {
        return false;
    }
}
