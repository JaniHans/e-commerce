package backend.dto.login.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class ForgotPasswordRequest {

    @NotBlank(message = "Enter email")
    @Email(message = "Enter email")
    @Size(min = 7, max = 64, message = "Email must be between 7 and 64 characters")
    private String email;

    private String captchaToken;
}
