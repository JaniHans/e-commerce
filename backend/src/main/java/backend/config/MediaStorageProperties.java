package backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

@Validated
@Getter
@Setter
@ConfigurationProperties(prefix = "app.media")
public class MediaStorageProperties {

    @NotBlank
    private String publicBaseUrl;

}
