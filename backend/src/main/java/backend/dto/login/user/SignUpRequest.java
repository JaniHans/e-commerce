package backend.dto.login.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@RequiredArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class SignUpRequest {

    @Email(message = "Enter email")
    @Size(min = 7, max = 64, message = "Email must be between 7 and 64 characters")
    private String email;
    @NotEmpty
    @Size(min = 5, max = 64, message = "Password must be between 5 and 64 characters")
    private String password;

    private String captchaToken;
}
