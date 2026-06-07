package backend.interfaces;

import java.time.Duration;

public interface RefreshCookieToken {

    String getRefreshToken();
    Duration getExp();
}
