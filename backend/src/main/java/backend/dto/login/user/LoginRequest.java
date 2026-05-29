package backend.dto.login.user;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class LoginRequest {

    @NotBlank(message = "Enter username or email")
    @Size(min = 3, max = 64, message = "Username must be between 3 and 64 characters")
    private String userNameOrEmail;

    @NotBlank(message = "Enter your password")
    @Size(min = 5, max = 64, message = "Password must be between 5 and 64 characters")
    private String password;

}
