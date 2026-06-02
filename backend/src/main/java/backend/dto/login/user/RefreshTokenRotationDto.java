package backend.dto.login.user;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;


@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class RefreshTokenRotationDto {

    private String refreshToken;
    private Duration exp;
    private String accessToken;
}
