package backend.service.product;

import backend.config.MediaStorageProperties;
import org.springframework.stereotype.Service;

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
}
