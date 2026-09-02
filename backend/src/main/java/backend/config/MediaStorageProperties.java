package backend.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Public media URL base, resize variant caps, and optional S3 write settings.
 * <p>
 * Bound from {@code app.media.*}. Variant names, suffixes, and max widths stay
 * in configuration so catalog code never hard-codes pixel sizes or object-key
 * suffixes. S3 bucket and region are optional: the application starts without
 * them and variant generation becomes a no-op.
 * </p>
 */
@Validated
@Getter
@Setter
@ConfigurationProperties(prefix = "app.media")
public class MediaStorageProperties {

    @NotBlank
    private String publicBaseUrl;

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private VariantSpec thumb = new VariantSpec();

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private VariantSpec card = new VariantSpec();

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private VariantSpec full = new VariantSpec();

    @NotNull
    @DecimalMin("0.1")
    @DecimalMax("1.0")
    private Double jpegQuality;

    @NotNull
    private Duration downloadTimeout;

    @Valid
    @NotNull
    @NestedConfigurationProperty
    private S3Properties s3 = new S3Properties();

    /**
     * Returns whether PutObject/HeadObject can run. Empty bucket or region means
     * local/CI start without AWS credentials.
     */
    public boolean isS3WriteConfigured() {
        return s3 != null
                && hasText(s3.getBucket())
                && hasText(s3.getRegion());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * One named image size: map key, object-key suffix, and max CSS-independent width.
     */
    @Getter
    @Setter
    public static class VariantSpec {

        @NotBlank
        private String name;

        @Min(1)
        private int maxWidth;

        /** Inserted before the file extension, e.g. {@code -thumb}. Empty for {@code full}. */
        @NotNull
        private String suffix = "";
    }

    /**
     * Optional S3 write target. Credentials come from the standard AWS environment.
     */
    @Getter
    @Setter
    public static class S3Properties {

        private String bucket = "";

        private String region = "";

        /** Custom endpoint for MinIO; leave blank for AWS. */
        private String endpoint = "";
    }
}
