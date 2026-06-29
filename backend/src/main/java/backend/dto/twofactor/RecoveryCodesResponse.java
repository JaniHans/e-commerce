package backend.dto.twofactor;

import java.util.List;

/**
 * One-time disclosure of freshly generated recovery codes.
 *
 * @param recoveryCodes the plaintext recovery codes, shown to the user exactly once
 */
public record RecoveryCodesResponse(List<String> recoveryCodes) {
}
