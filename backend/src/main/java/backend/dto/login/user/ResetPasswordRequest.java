package backend.dto.login.user;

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
public class ResetPasswordRequest {

    @NotBlank(message = "Enter reset token")
    @Size(max = 512, message = "Reset token must not exceed 512 characters")
    private String token;

    @NotBlank(message = "Enter your new password")
    @Size(min = 5, max = 64, message = "Password must be between 5 and 64 characters")
    private String newPassword;
}
