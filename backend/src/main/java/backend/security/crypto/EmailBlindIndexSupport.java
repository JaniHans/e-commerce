package backend.security.crypto;

/**
 * Makes the configured email blind-index available to JPA entity callbacks and repositories.
 */
public final class EmailBlindIndexSupport {

    private static volatile EmailBlindIndex index;

    private EmailBlindIndexSupport() {
    }

    public static void setIndex(EmailBlindIndex configuredIndex) {
        index = configuredIndex;
    }

    public static String hash(String email) {
        EmailBlindIndex current = index;
        if (current == null) {
            throw new IllegalStateException("Email blind-index is not configured");
        }
        return current.hash(email);
    }
}
