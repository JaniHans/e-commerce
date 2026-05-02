package backend.dto.login.user;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@RequiredArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class SignUpRequest {

    @NotBlank(message = "Enter username or email")
    private String userNameOrEmail;
    @NotEmpty
    private String password;
}
