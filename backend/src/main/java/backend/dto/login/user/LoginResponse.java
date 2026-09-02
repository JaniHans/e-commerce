package backend.dto.login.user;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class LoginResponse {

    private String id;
    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private String message;
    private boolean status;
    private String authority;

    /**
     * Single backend source of truth signaling that the password step succeeded but a
     * second factor is still required. When {@code true} no access token or refresh cookie
     * is issued and {@link #challengeId} carries the server-minted correlator instead.
     */
    private boolean twoFactorRequired;

    /** Short-lived, single-use correlator for {@code POST /api/auth/2fa/verify}. */
    private String challengeId;

    /**
     * When {@code true} the password step succeeded for an {@code ADMIN} who still needs to
     * enrol TOTP. An enrolment-scoped access token is returned; no refresh cookie is issued.
     */
    private boolean adminTwoFactorEnrollmentRequired;

    /**
     * Profile first name for the Welcome greeting. Null when the profile has no first name.
     * Never an email address.
     */
    private String firstName;
}
