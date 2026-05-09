package backend.dto.login.user;

import jakarta.validation.constraints.NotBlank;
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

    @NotBlank(message = "Enter email")
    @Size(min = 7, max = 35, message = "Username must be between 7 and 35 characters")
    private String email;
    @NotEmpty
    private String password;
}
