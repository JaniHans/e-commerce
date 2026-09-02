package backend.media;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory {@link MediaObjectStore} for unit tests. Keys are overwritten on put.
 */
public final class InMemoryMediaObjectStore implements MediaObjectStore {

    private final ConcurrentHashMap<String, byte[]> objects = new ConcurrentHashMap<>();

    @Override
    public Optional<byte[]> get(String key) {
        if (key == null) {
            return Optional.empty();
        }
        byte[] bytes = objects.get(key);
        return bytes == null ? Optional.empty() : Optional.of(bytes.clone());
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        if (key == null || bytes == null) {
            return;
        }
        objects.put(key, bytes.clone());
    }

    @Override
    public boolean exists(String key) {
        return key != null && objects.containsKey(key);
    }

    @Override
    public boolean isWritable() {
        return true;
    }
}
