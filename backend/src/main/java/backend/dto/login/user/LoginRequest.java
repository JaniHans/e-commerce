package backend.dto.login.user;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class LoginRequest {

    @NotBlank(message = "Enter username or email")
    @Max(30)
    private String userNameOrEmail;

    @NotBlank(message = "Enter your password")
    private String password;

}
