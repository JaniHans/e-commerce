package backend.dto.login.user;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class AuthResponse {

    private String accessToken;
    private String tokenType;
    private long expiresIn;
    private String message;

    /**
     * Profile first name for the Welcome greeting. Null when the profile has no first name.
     * Never an email address.
     */
    private String firstName;
}
