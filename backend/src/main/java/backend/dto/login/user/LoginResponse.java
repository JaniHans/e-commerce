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
}
