package backend.service.product;

import backend.config.MediaStorageProperties;
import backend.config.SeedProperties;
import backend.entity.Category;
import backend.entity.Dimension;
import backend.entity.Product;
import backend.entity.ProductImage;
import backend.repository.CategoryRepository;
import backend.repository.ProductImageRepository;
import backend.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.math.BigDecimal;
import java.time.Instant;

@Component
@Profile("dev")
public class CatalogDevSeeder implements ApplicationRunner {

    private static final Logger logger = LoggerFactory.getLogger(CatalogDevSeeder.class);

    private final SeedProperties seedProperties;
    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final CategoryRepository categoryRepository;
    private final S3Client s3Client;
    private final MediaStorageProperties mediaStorageProperties;

    public CatalogDevSeeder(
            SeedProperties seedProperties,
            ProductRepository productRepository,
            ProductImageRepository productImageRepository,
            CategoryRepository categoryRepository,
            S3Client s3Client,
            MediaStorageProperties mediaStorageProperties) {
        this.seedProperties = seedProperties;
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.categoryRepository = categoryRepository;
        this.s3Client = s3Client;
        this.mediaStorageProperties = mediaStorageProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!seedProperties.isEnabled() || productRepository.existsByDeletedAtIsNull()) {
            return;
        }

        ensureBucketExists();
        Category candles = saveCategory("Candles");
        Category decorations = saveCategory("Decorations");

        Product lavender = saveProduct(
                "Lavender Soy Candle",
                "Hand-poured soy candle with lavender scent.",
                new BigDecimal("18.50"),
                40,
                "NaturalMente",
                320,
                90,
                75,
                95,
                candles
        );
        Product vanilla = saveProduct(
                "Vanilla Bean Candle",
                "Warm vanilla fragrance for cozy evenings.",
                new BigDecimal("16.00"),
                55,
                "NaturalMente",
                300,
                85,
                75,
                90,
                candles
        );
        Product teaLightHolder = saveProduct(
                "Ceramic Tea Light Holder",
                "Matte ceramic holder for standard tea lights.",
                new BigDecimal("12.75"),
                30,
                "HomeGlow",
                180,
                60,
                60,
                45,
                decorations
        );
        Product brassPlate = saveProduct(
                "Brass Candle Plate",
                "Polished brass plate for pillar candles.",
                new BigDecimal("22.00"),
                20,
                "HomeGlow",
                250,
                15,
                120,
                5,
                decorations
        );

        String lavenderKey = "products/seed/lavender-candle.webp";
        String vanillaKey = "products/seed/vanilla-candle.webp";
        String teaLightKey = "products/seed/tea-light-holder.webp";
        String brassKey = "products/seed/brass-plate.webp";

        uploadPlaceholder("seed/products/lavender-candle.webp", lavenderKey);
        uploadPlaceholder("seed/products/vanilla-candle.webp", vanillaKey);
        uploadPlaceholder("seed/products/tea-light-holder.webp", teaLightKey);
        uploadPlaceholder("seed/products/brass-plate.webp", brassKey);

        saveImage(lavender, lavenderKey, "Lavender Soy Candle", true);
        saveImage(vanilla, vanillaKey, "Vanilla Bean Candle", true);
        saveImage(teaLightHolder, teaLightKey, "Ceramic Tea Light Holder", true);
        saveImage(brassPlate, brassKey, "Brass Candle Plate", true);

        logger.info("Dev catalog seed data created");
    }

    private Category saveCategory(String name) {
        return categoryRepository.findByName(name).orElseGet(() -> {
            Category category = new Category();
            category.setName(name);
            category.setCreatedAt(Instant.now());
            return categoryRepository.save(category);
        });
    }

    private Product saveProduct(
            String name,
            String description,
            BigDecimal price,
            long stockQuantity,
            String brand,
            int weightGrams,
            Integer lengthMm,
            Integer widthMm,
            Integer heightMm,
            Category category) {
        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setPrice(price);
        product.setStockQuantity(stockQuantity);
        product.setBrand(brand);
        product.setWeightGrams(weightGrams);
        product.setDimension(buildDimension(lengthMm, widthMm, heightMm));
        product.setCategory(category);
        product.setCreatedAt(Instant.now());
        product.setUpdatedAt(Instant.now());
        return productRepository.save(product);
    }

    private void saveImage(Product product, String objectKey, String altText, boolean primary) {
        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setObjectKey(objectKey);
        image.setAltText(altText);
        image.setContentType("image/webp");
        image.setPrimary(primary);
        image.setSortOrder(0);
        image.setCreatedAt(Instant.now());
        productImageRepository.save(image);
    }

    private Dimension buildDimension(Integer lengthMm, Integer widthMm, Integer heightMm) {
        Dimension dimension = new Dimension();
        dimension.setLengthMm(lengthMm);
        dimension.setWidthMm(widthMm);
        dimension.setHeightMm(heightMm);
        return dimension;
    }

    private void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(mediaStorageProperties.getBucket()).build());
        } catch (NoSuchBucketException exception) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(mediaStorageProperties.getBucket()).build());
        }
    }

    private void uploadPlaceholder(String classpathLocation, String objectKey) {
        try (var inputStream = getClass().getClassLoader().getResourceAsStream(classpathLocation)) {
            if (inputStream == null) {
                byte[] placeholder = minimalPng();
                s3Client.putObject(
                        PutObjectRequest.builder()
                                .bucket(mediaStorageProperties.getBucket())
                                .key(objectKey)
                                .contentType("image/png")
                                .build(),
                        RequestBody.fromBytes(placeholder)
                );
                return;
            }
            byte[] bytes = inputStream.readAllBytes();
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(mediaStorageProperties.getBucket())
                            .key(objectKey)
                            .contentType("image/webp")
                            .build(),
                    RequestBody.fromBytes(bytes)
            );
        } catch (Exception exception) {
            logger.warn("Could not upload seed asset {}: {}", objectKey, exception.getMessage());
        }
    }

    private byte[] minimalPng() {
        return new byte[]{
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
                0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4,
                (byte) 0x89, 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
                0x54, 0x78, (byte) 0x9C, 0x63, 0x00, 0x01, 0x00, 0x00,
                0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, (byte) 0xB4, 0x00,
                0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte) 0xAE,
                0x42, 0x60, (byte) 0x82
        };
    }
}
