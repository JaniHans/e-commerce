package backend.service.product;

/**
 * Object-key convention for derived image variants.
 * <p>
 * {@code candles/ball_bubble.jpg} plus suffix {@code -thumb} becomes
 * {@code candles/ball_bubble-thumb.jpg}. Read mapping is string concatenation,
 * not image processing.
 * </p>
 */
public final class ProductImageKeys {

    private ProductImageKeys() {
    }

    /**
     * Inserts {@code suffix} before the file extension of {@code originalKey}.
     *
     * @param originalKey stored {@code image_object_key}
     * @param suffix      configured suffix such as {@code -thumb}
     * @return derived object key, or {@code originalKey} when it has no extension
     */
    public static String variantKey(String originalKey, String suffix) {
        if (originalKey == null || originalKey.isBlank()) {
            return originalKey;
        }
        String safeSuffix = suffix == null ? "" : suffix;
        int slash = originalKey.lastIndexOf('/');
        int dot = originalKey.lastIndexOf('.');
        if (dot <= slash) {
            return originalKey + safeSuffix;
        }
        return originalKey.substring(0, dot) + safeSuffix + originalKey.substring(dot);
    }
}
