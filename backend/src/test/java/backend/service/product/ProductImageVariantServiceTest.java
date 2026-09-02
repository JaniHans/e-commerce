package backend.service.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import backend.config.MediaStorageProperties;
import backend.media.InMemoryMediaObjectStore;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProductImageVariantServiceTest {

    private InMemoryMediaObjectStore store;
    private ProductImageVariantService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryMediaObjectStore();
        service = new ProductImageVariantService(store, mediaProperties());
    }

    @Test
    void generateWritesThumbAndCardAndLeavesFullAsOriginalKey() throws Exception {
        store.put("candles/ball_bubble.jpg", jpeg(400, 200), "image/jpeg");

        service.generateVariants("candles/ball_bubble.jpg");

        assertThat(store.exists("candles/ball_bubble.jpg")).isTrue();
        assertThat(store.exists("candles/ball_bubble-thumb.jpg")).isTrue();
        assertThat(store.exists("candles/ball_bubble-card.jpg")).isTrue();
        assertThat(store.exists("candles/ball_bubble-full.jpg")).isFalse();
        assertThat(size("candles/ball_bubble-thumb.jpg")).isEqualTo(new int[] {160, 80});
        assertThat(size("candles/ball_bubble-card.jpg")).isEqualTo(new int[] {400, 200});
    }

    @Test
    void generatePreservesAspectRatio() throws Exception {
        store.put("wide.jpg", jpeg(400, 200), "image/jpeg");

        service.generateVariants("wide.jpg");

        int[] thumb = size("wide-thumb.jpg");
        assertThat(thumb[0] * 200).isEqualTo(thumb[1] * 400);
    }

    @Test
    void generateIsIdempotentOverwrite() throws Exception {
        store.put("mug.jpg", jpeg(400, 200), "image/jpeg");
        service.generateVariants("mug.jpg");
        byte[] firstThumb = store.get("mug-thumb.jpg").orElseThrow();

        service.generateVariants("mug.jpg");

        assertThat(store.get("mug-thumb.jpg").orElseThrow()).isNotEmpty();
        assertThat(size("mug-thumb.jpg")).isEqualTo(sizeFrom(firstThumb));
    }

    @Test
    void missingOriginalDoesNotThrow() {
        assertThatCode(() -> service.generateVariants("missing.jpg")).doesNotThrowAnyException();
        assertThatCode(() -> service.generateSafely("missing.jpg")).doesNotThrowAnyException();
        assertThat(store.exists("missing-thumb.jpg")).isFalse();
    }

    private int[] size(String key) throws IOException {
        return sizeFrom(store.get(key).orElseThrow());
    }

    private static int[] sizeFrom(byte[] bytes) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
        return new int[] {image.getWidth(), image.getHeight()};
    }

    private static byte[] jpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.ORANGE);
        graphics.fillRect(0, 0, width, height);
        graphics.dispose();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", output);
        return output.toByteArray();
    }

    private static MediaStorageProperties mediaProperties() {
        MediaStorageProperties properties = new MediaStorageProperties();
        properties.setPublicBaseUrl("https://cdn.example.test");
        properties.setJpegQuality(0.85);
        properties.setDownloadTimeout(Duration.ofSeconds(2));
        properties.setThumb(spec("thumb", 160, "-thumb"));
        properties.setCard(spec("card", 480, "-card"));
        properties.setFull(spec("full", 1440, ""));
        return properties;
    }

    private static MediaStorageProperties.VariantSpec spec(String name, int maxWidth, String suffix) {
        MediaStorageProperties.VariantSpec variant = new MediaStorageProperties.VariantSpec();
        variant.setName(name);
        variant.setMaxWidth(maxWidth);
        variant.setSuffix(suffix);
        return variant;
    }
}
