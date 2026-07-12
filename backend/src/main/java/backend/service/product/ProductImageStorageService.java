package backend.service.product;

import backend.config.MediaStorageProperties;
import backend.entity.Product;
import backend.entity.ProductImage;
import backend.exception.InvalidImageException;
import backend.repository.ProductImageRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ProductImageStorageService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    private static final Map<String, byte[]> MAGIC_BYTES = Map.of(
            "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF},
            "image/png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47},
            "image/webp", "RIFF".getBytes()
    );

    private final S3Client s3Client;
    private final MediaStorageProperties mediaStorageProperties;
    private final ProductImageRepository productImageRepository;

    public ProductImageStorageService(
            S3Client s3Client,
            MediaStorageProperties mediaStorageProperties,
            ProductImageRepository productImageRepository) {
        this.s3Client = s3Client;
        this.mediaStorageProperties = mediaStorageProperties;
        this.productImageRepository = productImageRepository;
    }

    public ProductImage store(Product product, MultipartFile file, String altText, boolean primary) {
        validateUpload(file);

        String extension = extensionForContentType(file.getContentType());
        String objectKey = "products/" + product.getId() + "/" + UUID.randomUUID() + extension;

        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(mediaStorageProperties.getBucket())
                    .key(objectKey)
                    .contentType(file.getContentType())
                    .build();
            s3Client.putObject(putObjectRequest, RequestBody.fromBytes(file.getBytes()));
        } catch (IOException exception) {
            throw new InvalidImageException("Failed to read uploaded image");
        }

        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setObjectKey(objectKey);
        image.setAltText(altText);
        image.setContentType(file.getContentType());
        image.setFileSize(file.getSize());
        image.setPrimary(primary);
        image.setSortOrder((int) productImageRepository.countByProductIdAndDeletedAtIsNull(product.getId()));
        image.setCreatedAt(Instant.now());
        return productImageRepository.save(image);
    }

    public void deleteObject(ProductImage image) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(mediaStorageProperties.getBucket())
                .key(image.getObjectKey())
                .build());
        image.setDeletedAt(Instant.now());
        productImageRepository.save(image);
    }

    public String buildPublicUrl(String objectKey) {
        String baseUrl = mediaStorageProperties.getPublicBaseUrl();
        if (baseUrl.endsWith("/")) {
            return baseUrl + objectKey;
        }
        return baseUrl + "/" + objectKey;
    }

    private void validateUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("Image file is required");
        }
        if (file.getSize() > mediaStorageProperties.getMaxFileSize()) {
            throw new InvalidImageException("Image exceeds maximum allowed size");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new InvalidImageException("Unsupported image content type");
        }

        try {
            byte[] bytes = file.getBytes();
            byte[] expectedMagic = MAGIC_BYTES.get(contentType.toLowerCase(Locale.ROOT));
            if (expectedMagic != null && !startsWith(bytes, expectedMagic)) {
                throw new InvalidImageException("Image content does not match declared type");
            }
            if ("image/webp".equalsIgnoreCase(contentType) && (bytes.length < 12 || !new String(bytes, 8, 4).equals("WEBP"))) {
                throw new InvalidImageException("Image content does not match declared type");
            }
        } catch (IOException exception) {
            throw new InvalidImageException("Failed to validate uploaded image");
        }
    }

    private boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int index = 0; index < prefix.length; index++) {
            if (bytes[index] != prefix[index]) {
                return false;
            }
        }
        return true;
    }

    private String extensionForContentType(String contentType) {
        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new InvalidImageException("Unsupported image content type");
        };
    }
}
