package backend.service.product;

import backend.config.MediaStorageProperties;
import backend.media.MediaObjectStore;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;

/**
 * Derives thumb and card objects from the public original after admin writes.
 * <p>
 * Generation is synchronous and idempotent (same key overwrites). Failures are
 * logged and never abort product persistence. {@code full} is the original key.
 * </p>
 */
@Service
public class ProductImageVariantService {

    private static final Logger logger = LoggerFactory.getLogger(ProductImageVariantService.class);
    private static final String JPEG_CONTENT_TYPE = "image/jpeg";

    private final MediaObjectStore mediaObjectStore;
    private final MediaStorageProperties mediaStorageProperties;

    public ProductImageVariantService(
            MediaObjectStore mediaObjectStore,
            MediaStorageProperties mediaStorageProperties) {
        this.mediaObjectStore = mediaObjectStore;
        this.mediaStorageProperties = mediaStorageProperties;
    }

    /**
     * Generates variants and swallows failures so product create/patch can commit.
     *
     * @param objectKey stored original object key, ignored when blank
     */
    public void generateSafely(String objectKey) {
        try {
            generateVariants(objectKey);
        } catch (RuntimeException ex) {
            logger.warn("Product image variant generation failed for key {}: {}", objectKey, ex.getMessage());
        }
    }

    /**
     * Writes thumb and card objects for {@code objectKey}. Overwrites existing variants.
     *
     * @param objectKey stored original object key
     */
    public void generateVariants(String objectKey) {
        if (objectKey == null || objectKey.isBlank() || !mediaObjectStore.isWritable()) {
            return;
        }
        Optional<byte[]> original = mediaObjectStore.get(objectKey);
        if (original.isEmpty()) {
            logger.warn("Original image missing for key {}; variants not generated", objectKey);
            return;
        }
        BufferedImage source = readImage(original.get());
        writeVariant(objectKey, mediaStorageProperties.getThumb(), source);
        writeVariant(objectKey, mediaStorageProperties.getCard(), source);
    }

    private void writeVariant(
            String originalKey,
            MediaStorageProperties.VariantSpec spec,
            BufferedImage source) {
        String variantKey = ProductImageKeys.variantKey(originalKey, spec.getSuffix());
        byte[] jpeg = resizeJpeg(source, spec.getMaxWidth(), mediaStorageProperties.getJpegQuality());
        mediaObjectStore.put(variantKey, jpeg, JPEG_CONTENT_TYPE);
    }

    private static BufferedImage readImage(byte[] bytes) {
        try (ByteArrayInputStream input = new ByteArrayInputStream(bytes)) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                throw new IllegalArgumentException("Original bytes are not a readable image");
            }
            return image;
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not decode original image", ex);
        }
    }

    private static byte[] resizeJpeg(BufferedImage source, int maxWidth, double quality) {
        int targetWidth = Math.min(maxWidth, source.getWidth());
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Thumbnails.of(source)
                    .width(targetWidth)
                    .keepAspectRatio(true)
                    .outputQuality(quality)
                    .outputFormat("jpg")
                    .toOutputStream(output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not resize image variant", ex);
        }
    }
}
