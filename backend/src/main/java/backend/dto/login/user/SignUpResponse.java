package backend.dto.login.user;



import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class SignUpResponse {


    private UUID id;
    private String userNameOrEmail;
    private Instant createdAt;
    private boolean created;
    private String message;
}
