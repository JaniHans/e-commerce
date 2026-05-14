package backend.controller;

import backend.dto.login.user.LoginRequest;
import backend.dto.login.user.LoginResponse;
import backend.dto.login.user.RefreshTokenDto;
import backend.dto.login.user.RefreshTokenRotationDto;
import backend.dto.login.user.SignUpRequest;
import backend.dto.login.user.SignUpResponse;
import backend.service.AuthService;
import backend.service.RefreshTokenService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    public AuthController(AuthService authService, RefreshTokenService refreshTokenService) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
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
        Cookie cookie = new Cookie("refresh", tokenDto.getRefreshToken());
        cookie.setMaxAge(tokenDto.getExp().getNano());
        cookie.setHttpOnly(false);
        cookie.setSecure(false);

        httpResponse.addCookie(cookie);

        return ResponseEntity.ok(response);

    }

    @PostMapping("/auth/register")
    public ResponseEntity<SignUpResponse> signup(@RequestBody @Valid SignUpRequest signUpRequest) {
        SignUpResponse response = authService.register(signUpRequest);
        URI location = URI.create("/api/users/" + response.getId());

        return ResponseEntity.created(location).body(response);
    }
    @PostMapping("/auth/refresh")
    public ResponseEntity<?> refresh(HttpServletRequest request) {

        Optional<Cookie> cookie = Arrays.stream(request.getCookies()).filter(cookie1 -> cookie1.getName().equals("refresh")).findFirst();

        if (cookie.isEmpty()) {
            //TODO Trigger logout
        }
        Cookie cookie1 = cookie.get();

        RefreshTokenRotationDto refreshTokenRotationDto = refreshTokenService.rotateRefreshToken(cookie1.getName());



    }
}

