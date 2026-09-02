package backend.service.product;

import backend.config.MediaStorageProperties;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class ProductImageStorageService {

    private final MediaStorageProperties mediaStorageProperties;

    public ProductImageStorageService(MediaStorageProperties mediaStorageProperties) {
        this.mediaStorageProperties = mediaStorageProperties;
    }

    public String buildPublicUrl(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return null;
        }
        String baseUrl = mediaStorageProperties.getPublicBaseUrl();
        if (baseUrl.endsWith("/")) {
            return baseUrl + objectKey;
        }
        return baseUrl + "/" + objectKey;
    }

    /**
     * Builds public URLs for configured variants from the object-key convention.
     * {@code full} is always the original key. Missing keys yield an empty map.
     *
     * @param objectKey stored {@code image_object_key}
     * @return unmodifiable map of variant name to public URL
     */
    public Map<String, String> buildVariantUrls(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return Map.of();
        }
        LinkedHashMap<String, String> variants = new LinkedHashMap<>();
        variants.put(mediaStorageProperties.getFull().getName(), buildPublicUrl(objectKey));
        variants.put(
                mediaStorageProperties.getThumb().getName(),
                buildPublicUrl(ProductImageKeys.variantKey(objectKey, mediaStorageProperties.getThumb().getSuffix())));
        variants.put(
                mediaStorageProperties.getCard().getName(),
                buildPublicUrl(ProductImageKeys.variantKey(objectKey, mediaStorageProperties.getCard().getSuffix())));
        return Collections.unmodifiableMap(variants);
    }
}
