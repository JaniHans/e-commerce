package backend.security.twofactor;

import backend.config.TwoFactorProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;

/**
 * Time-based one-time password generator and verifier implementing RFC 6238 / RFC 4226.
 * <p>
 * Uses HMAC-SHA1 with a 30-second time step and 6-digit codes, matching the defaults of
 * common authenticator apps. Verification accepts a small clock-skew window on either
 * side of the current step.
 * </p>
 */
@Service
public class TotpService {

    private static final String HMAC_ALGORITHM = "HmacSHA1";
    private static final int SECRET_BYTES = 20;

    private final TwoFactorProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    public TotpService(TwoFactorProperties properties) {
        this.properties = properties;
    }

    /**
     * Generates a new random Base32-encoded TOTP shared secret.
     *
     * @return a freshly generated Base32 secret
     */
    public String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTES];
        secureRandom.nextBytes(bytes);
        return Base32.encode(bytes);
    }

    /**
     * Builds the {@code otpauth://} provisioning URI consumed by authenticator apps and QR codes.
     *
     * @param accountLabel a human-readable account identifier (e.g. the user email)
     * @param base32Secret the Base32-encoded shared secret
     * @return the otpauth URI describing this TOTP credential
     */
    public String buildOtpAuthUri(String accountLabel, String base32Secret) {
        String issuer = properties.getIssuer();
        String label = encode(issuer + ":" + accountLabel);
        return "otpauth://totp/" + label
                + "?secret=" + base32Secret
                + "&issuer=" + encode(issuer)
                + "&algorithm=SHA1"
                + "&digits=" + properties.getCodeDigits()
                + "&period=" + properties.getTimeStepSeconds();
    }

    /**
     * Verifies a user-supplied code against the shared secret for the current time window.
     *
     * @param base32Secret the Base32-encoded shared secret
     * @param code the 6-digit code supplied by the user
     * @return {@code true} if the code matches the current or an adjacent time step
     */
    public boolean verifyCode(String base32Secret, String code) {
        if (code == null) {
            return false;
        }
        String normalized = code.trim();
        if (!normalized.matches("\\d{" + properties.getCodeDigits() + "}")) {
            return false;
        }
        byte[] key = Base32.decode(base32Secret);
        long currentStep = stepFor(Instant.now());
        byte[] expectedBytes = normalized.getBytes(StandardCharsets.UTF_8);
        int window = properties.getVerificationWindow();
        for (int offset = -window; offset <= window; offset++) {
            String candidate = formatCode(generateForStep(key, currentStep + offset));
            if (MessageDigest.isEqual(candidate.getBytes(StandardCharsets.UTF_8), expectedBytes)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Generates the TOTP code valid at a specific instant.
     * <p>
     * Exposed primarily to allow deterministic testing against RFC 6238 vectors and to let
     * callers compute the current code where needed.
     * </p>
     *
     * @param base32Secret the Base32-encoded shared secret
     * @param time the instant to compute the code for
     * @return the formatted 6-digit code
     */
    public String generateCode(String base32Secret, Instant time) {
        byte[] key = Base32.decode(base32Secret);
        return formatCode(generateForStep(key, stepFor(time)));
    }

    private long stepFor(Instant time) {
        return Math.floorDiv(time.getEpochSecond(), (long) properties.getTimeStepSeconds());
    }

    private int generateForStep(byte[] key, long step) {
        try {
            byte[] counter = ByteBuffer.allocate(Long.BYTES).putLong(step).array();
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            byte[] hash = mac.doFinal(counter);
            int truncationOffset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[truncationOffset] & 0x7F) << 24)
                    | ((hash[truncationOffset + 1] & 0xFF) << 16)
                    | ((hash[truncationOffset + 2] & 0xFF) << 8)
                    | (hash[truncationOffset + 3] & 0xFF);
            return binary % modulo();
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("Unable to compute TOTP code", exception);
        }
    }

    private int modulo() {
        return (int) Math.pow(10, properties.getCodeDigits());
    }

    private String formatCode(int code) {
        return String.format("%0" + properties.getCodeDigits() + "d", code);
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
