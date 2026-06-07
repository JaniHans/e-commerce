package backend.dto.login.user;

import backend.interfaces.RefreshCookieToken;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class RefreshTokenDto implements RefreshCookieToken {

    private String refreshToken;
    private Duration exp;
}
