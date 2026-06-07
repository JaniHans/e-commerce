package backend.controller;

import backend.config.JwtProperties;
import backend.dto.login.user.AuthResponse;
import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.login.user.RefreshTokenRotationDto;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.interfaces.RefreshCookieToken;
import backend.service.AuthService;
import backend.service.RefreshTokenService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api")

public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);
    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final JwtProperties jwtProperties;

    public AuthController(AuthService authService, RefreshTokenService refreshTokenService, JwtProperties jwtProperties) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
        this.jwtProperties = jwtProperties;
    }
    @GetMapping("/demo")
    public String demo() {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        logger.info("User is authenticated: {}, user principal: {}, user authorities: {}", authentication.getName(), authentication.getPrincipal(), authentication.getAuthorities());

        return "You are authenticated";
    }
    @PostMapping("/auth/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest loginRequest, HttpServletResponse httpResponse) {

        LoginResponse response = authService.login(loginRequest);
        // call refreshTokenService
        RefreshTokenDto tokenDto = refreshTokenService.issueInitialRefreshToken(UUID.fromString(response.getId()));
        //add new cookie
        addCookieForTheBrowser(tokenDto, httpResponse);
        //add new cookie
        return ResponseEntity.ok(response);
    }

    @PostMapping("/auth/register")
    public ResponseEntity<SignUpResponse> signup(@RequestBody @Valid SignUpRequest signUpRequest) {
        SignUpResponse response = authService.register(signUpRequest);
        URI location = URI.create("/api/users/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }
    @PostMapping("/auth/refresh")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest request, HttpServletResponse httpResponse) {

        String cookie = getCookieValue(request);
        if (cookie.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        RefreshTokenRotationDto refreshTokenRotationDto = refreshTokenService.rotateRefreshToken(cookie);
        addCookieForTheBrowser(refreshTokenRotationDto, httpResponse);
        return ResponseEntity.ok(new AuthResponse(refreshTokenRotationDto.getAccessToken(), "Bearer", jwtProperties.getAccessExpiry().getSeconds(), "You are again authenticated!"));
    }

    /**
     * logs out and clears the cookies
     * returns true old refresh token is being revocated alongside its family members
     * @param request
     * @return
     */
    @PostMapping("/auth/logout")
    public ResponseEntity logout(HttpServletRequest request, HttpServletResponse httpResponse) {
        String cookie = getCookieValue(request);
        if (cookie.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
        }
        refreshTokenService.logout(cookie); //
        //remove cookie
        removeCookieForTheBrowser(httpResponse);
        return ResponseEntity.noContent().build();
    }
    private void removeCookieForTheBrowser(HttpServletResponse httpResponse) {
        Cookie newCookie = new Cookie("refresh", "");
        newCookie.setHttpOnly(true);
        newCookie.setSecure(false);
        newCookie.setPath("/");
        newCookie.setMaxAge(0);
        httpResponse.addCookie(newCookie);
    }
    private void addCookieForTheBrowser(RefreshCookieToken tokenDto, HttpServletResponse httpResponse) {
        Cookie cookie = new Cookie("refresh", tokenDto.getRefreshToken());
        cookie.setMaxAge((int) tokenDto.getExp().toSeconds());
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        httpResponse.addCookie(cookie);
    }
    private String getCookieValue(HttpServletRequest request) {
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

