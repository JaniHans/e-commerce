package backend.config;

import backend.security.crypto.AesGcmFieldEncryptor;
import backend.security.crypto.CryptoSupport;
import backend.security.crypto.EmailBlindIndex;
import backend.security.crypto.EmailBlindIndexSupport;
import backend.security.crypto.FieldEncryptor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the at-rest encryptor used by JPA {@code UserType} mappings.
 * <p>
 * Kept out of {@code SecurityConfig} so {@code SecurityFilterChain} stays unchanged.
 * </p>
 */
@Configuration
@EnableConfigurationProperties(OrderDataEncryptionProperties.class)
public class OrderDataEncryptionConfig {

    /**
     * Single {@link FieldEncryptor} bean for the application.
     *
     * @param properties Base64 256-bit key from {@code ORDER_DATA_ENCRYPTION_KEY}
     * @return AES-GCM encryptor wired into {@link CryptoSupport}
     */
    @Bean
    public FieldEncryptor fieldEncryptor(OrderDataEncryptionProperties properties) {
        FieldEncryptor encryptor = new AesGcmFieldEncryptor(properties);
        CryptoSupport.setEncryptor(encryptor);
        return encryptor;
    }

    /**
     * Deterministic HMAC index for equality lookup of encrypted user emails.
     *
     * @param properties encryption key material used with domain separation
     * @return configured email blind-index
     */
    @Bean
    public EmailBlindIndex emailBlindIndex(OrderDataEncryptionProperties properties) {
        EmailBlindIndex index = new EmailBlindIndex(properties);
        EmailBlindIndexSupport.setIndex(index);
        return index;
    }
}
