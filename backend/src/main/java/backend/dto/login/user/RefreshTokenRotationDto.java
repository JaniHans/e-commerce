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
public class RefreshTokenRotationDto {

    private String refreshToken;
    private Instant exp;
    private String accessToken;
}
