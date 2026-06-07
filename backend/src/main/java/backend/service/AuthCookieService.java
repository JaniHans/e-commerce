package backend.service;

import backend.interfaces.RefreshCookieToken;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Optional;

@Service
public class AuthCookieService {

    public void removeCookieForTheBrowser(HttpServletResponse httpResponse) {
        Cookie newCookie = new Cookie("refresh", "");
        newCookie.setHttpOnly(true);
        newCookie.setSecure(false);
        newCookie.setPath("/");
        newCookie.setMaxAge(0);
        httpResponse.addCookie(newCookie);
    }
    public void addCookieForTheBrowser(RefreshCookieToken tokenDto, HttpServletResponse httpResponse) {
        Cookie cookie = new Cookie("refresh", tokenDto.getRefreshToken());
        cookie.setMaxAge((int) tokenDto.getExp().toSeconds());
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        httpResponse.addCookie(cookie);
    }
    public String getCookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return "";
        }
        Optional<Cookie> optionalCookie = Arrays.stream(cookies).filter(c -> c.getName().equals("refresh")).findFirst();
        if (optionalCookie.isEmpty()) {
            return "";
        }
        Cookie cookie = optionalCookie.get();
        return cookie.getValue();
    }
}
