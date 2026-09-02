package backend.dto.contact;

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
public class ContactRequest {

    @NotBlank(message = "Enter your name")
    @Size(max = 100, message = "Name must be at most 100 characters")
    private String name;

    @NotBlank(message = "Enter email")
    @Email(message = "Enter email")
    @Size(min = 7, max = 64, message = "Email must be between 7 and 64 characters")
    private String email;

    @NotBlank(message = "Enter a subject")
    @Size(max = 200, message = "Subject must be at most 200 characters")
    private String subject;

    @NotBlank(message = "Enter a message")
    @Size(max = 4000, message = "Message must be at most 4000 characters")
    private String message;

    private String captchaToken;
}
