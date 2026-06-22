package backend.dto.login.user;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public class ResetPasswordResponse {

    private String message;
    private boolean success;
}
