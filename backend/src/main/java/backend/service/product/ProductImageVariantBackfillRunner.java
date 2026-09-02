package backend.service.product;

import backend.config.MediaStorageProperties;
import backend.entity.Product;
import backend.media.MediaObjectStore;
import backend.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Idempotent startup backfill: generates missing thumb/card objects for existing
 * products. Safe on an empty database and when S3 write is not configured.
 */
@Component
public class ProductImageVariantBackfillRunner implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(ProductImageVariantBackfillRunner.class);

    private final ProductRepository productRepository;
    private final MediaObjectStore mediaObjectStore;
    private final MediaStorageProperties mediaStorageProperties;
    private final ProductImageVariantService productImageVariantService;

    public ProductImageVariantBackfillRunner(
            ProductRepository productRepository,
            MediaObjectStore mediaObjectStore,
            MediaStorageProperties mediaStorageProperties,
            ProductImageVariantService productImageVariantService) {
        this.productRepository = productRepository;
        this.mediaObjectStore = mediaObjectStore;
        this.mediaStorageProperties = mediaStorageProperties;
        this.productImageVariantService = productImageVariantService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            backfill();
        } catch (RuntimeException ex) {
            logger.warn("Product image variant backfill aborted: {}", ex.getMessage());
        }
    }

    private void backfill() {
        if (!mediaObjectStore.isWritable()) {
            logger.info("Product image variant backfill skipped: S3 write is not configured");
            return;
        }
        List<Product> products = productRepository.findByDeletedAtIsNullAndImageObjectKeyIsNotNull();
        int generated = 0;
        for (Product product : products) {
            generated += backfillProduct(product);
        }
        logger.info("Product image variant backfill finished, generated {}", generated);
    }

    private int backfillProduct(Product product) {
        String objectKey = product.getImageObjectKey();
        if (objectKey == null || objectKey.isBlank()) {
            return 0;
        }
        String thumbKey = ProductImageKeys.variantKey(
                objectKey,
                mediaStorageProperties.getThumb().getSuffix());
        try {
            if (mediaObjectStore.exists(thumbKey)) {
                return 0;
            }
            productImageVariantService.generateVariants(objectKey);
            return 1;
        } catch (RuntimeException ex) {
            logger.warn(
                    "Backfill failed for product {} key {}: {}",
                    product.getId(),
                    objectKey,
                    ex.getMessage());
            return 0;
        }
    }
}
