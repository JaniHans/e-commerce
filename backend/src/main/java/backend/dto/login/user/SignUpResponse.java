package backend.dto.login.user;



import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;


@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class SignUpResponse {


    private String id;
    private String email;
    private Instant createdAt;
    private boolean created;
    private String message;
    private String authority;
}
